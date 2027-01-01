package br.remoto.web.editor;

import br.remoto.core.model.signal.Modulation;
import br.remoto.web.i18n.Messages;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The screen Descending Commands with one card for each tract (issue #246): all that belongs to a tract is in its card, and
 * of its fields only those that its present choices use are in sight. The four tables it had before repeated the six tracts,
 * with 15 columns in the first, whether the scenario used them or not.
 *
 * <p>Only the page changes. The cells are those of the lists of the screen, with the same names, and a field out of sight is
 * in the form with its value and is posted like any other, so a save writes exactly what the lists wrote. The page with every
 * parameter ({@link AllParameters}) keeps the tracts side by side.
 *
 * <p>Each card says where the spikes of its tract come from (issue #275): ReMoto makes them, or they are the trains imported
 * from a file, which take their place. With imported trains the fields of the generator stay in sight, dimmed, with their
 * values, and a button takes the trains out.
 *
 * @param on  the tracts that are on, in the order of the lists
 * @param off the others, one line each
 */
public record TractCards(List<Card> on, List<Card> off) {

    /** The parts of the screen, in the order of {@code LegacyScreens.descendingCommands}. The noise has no card. */
    static final int COMMAND = 0;
    public static final int NOISE = 1;
    static final int SERIES = 2;
    static final int TRAINS = 3;
    static final int ORDER = 4;
    static final int DELAYS = 5;

    private static final List<String> PROCESS = List.of("quantity", "distribution", "std", "mean");
    private static final List<String> SIGNAL = List.of("cdSignal", "modType", "amp", "ini", "fin", "width", "freq", "delay", "modFreq",
            "modFactor");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * When a field of a tract is in sight: {@code TractSpikeGenerator} and {@code Modulation} use it, or may use it. Neither
     * this nor the dimming of a tract with imported trains is the mark "without effect" of the other screens
     * ({@link Field#onlyWith}), which the engine proves output by output: the Std of a Poisson tract, for one, still changes the
     * numbers drawn, and so the realization, and the generator of a tract with imported trains goes on drawing them.
     *
     * @param signals       the modulations that use it; {@code null} for any
     * @param withoutMean   it also counts with no modulation and no mean ISI: the tract then fires only from its start to its
     *                      end, and the target decides at what rate
     * @param distributions the distributions that use it; {@code null} for any
     * @param ofTheProcess  the point process uses it, and not a tract that fires imported trains, where it is dimmed
     */
    record Rule(List<String> signals, boolean withoutMean, List<String> distributions, boolean ofTheProcess) {

        boolean shows(String signal, double mean, String distribution) {
            return (distributions == null || distributions.contains(distribution) || Field.KEEP.equals(distribution))
                    && (signals == null || signals.contains(signal) || Field.KEEP.equals(signal)
                    || withoutMean && "none".equals(signal) && mean <= Modulation.T_TOLERANCE);
        }

        /** For editor.js, which applies the same rule as the choices change. */
        String json() {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("s", signals);
            r.put("z", withoutMean);
            r.put("d", distributions);
            return JSON.writeValueAsString(r);
        }
    }

    static Rule rule(String property) {
        return switch (property) {
            case "quantity", "synapticDelaySpread" -> new Rule(null, false, null, false);
            case "std" -> new Rule(null, false, List.of("Gm", "G"), true);
            case "orderSeries" -> new Rule(null, false, List.of("Gm"), true);
            case "modType" -> new Rule(List.of("constant", "ramp", "random", "sine", "square", "trapezoid", "triangle", "AM", "series"),
                    true, null, true);
            case "ini", "fin" -> new Rule(List.of("constant", "ramp", "random", "sine", "square", "trapezoid", "triangle", "AM"),
                    true, null, true);
            case "amp" -> new Rule(List.of("constant", "ramp", "random", "sine", "square", "trapezoid", "triangle", "AM"), false, null, true);
            case "width" -> new Rule(List.of("ramp", "square", "trapezoid", "triangle"), false, null, true);
            case "freq" -> new Rule(List.of("sine", "square", "AM"), false, null, true);
            case "delay" -> new Rule(List.of("sine", "AM"), false, null, true);
            case "modFreq", "modFactor" -> new Rule(List.of("AM"), false, null, true);
            case "rateSeries" -> new Rule(List.of("series"), false, null, true);
            default -> new Rule(null, false, null, true);
        };
    }

    /**
     * A field of a card.
     *
     * @param title    its name as the present choices make it: the Std of a gamma process is its order, and the peak is in ms or
     *                 in spikes/s with the target
     * @param titles   the names by the value of the choice that decides, as JSON for editor.js; {@code null} for one name
     * @param rule     {@link Rule#json}
     * @param shown    in sight with the values of the page
     */
    public record Item(ScreenView.Cell cell, String title, String titles, String equation, String rule, boolean shown) {

        public String property() {
            return TractCards.property(cell);
        }
    }

    /**
     * @param index    the place of the tract on the lists, which is that of its rate in {@link LegacyEditor#tractCommands}
     * @param whole    its axons stand for the whole descending command and its name does not say it ({@link WholeCommand#noted}),
     *                 so that a note beside the name does
     * @param advanced the fields few scenarios use; {@code open} when one of them has a value that counts
     * @param trains   what the save does with the imported trains, posted with the form; {@code null} in a tract without them
     * @param count    the number of imported trains
     */
    public record Card(int index, String key, String label, boolean whole, ScreenView.Cell active, List<Item> process,
                       List<Item> signal, List<Item> advanced, boolean open, LegacyEditor.TractCommand command,
                       ScreenView.Cell trains, int count) {

        /** The spikes of the tract are those of a file, and not those that ReMoto makes. */
        public boolean imported() {
            return trains != null && ConfAdapters.TractTrains.KEPT.equals(trains.selected());
        }

        /** Whether a save refused a value of this card, which then has to be in sight even with the tract off. */
        public boolean refused(java.util.Collection<String> names) {
            return names != null && java.util.stream.Stream.of(process, signal, advanced).flatMap(List::stream)
                    .anyMatch(i -> names.contains(i.cell().name()));
        }

        /** The same, for the fields under Advanced. */
        public boolean refusedInAdvanced(java.util.Collection<String> names) {
            return names != null && advanced.stream().anyMatch(i -> names.contains(i.cell().name()));
        }
    }

    /**
     * @param view     the screen, as {@link LegacyEditor#view} gives it
     * @param tracts   {@link LegacyEditor#tracts}
     * @param commands {@link LegacyEditor#tractCommands}
     * @param whole    {@link LegacyEditor#wholeCommand}
     * @return {@code null} when the lists are not what the cards expect: the page keeps the lists
     */
    public static TractCards of(ScreenView view, List<LegacyEditor.Tract> tracts, List<LegacyEditor.TractCommand> commands,
                                java.util.Set<String> whole) {
        List<ScreenView.Section> sections = view.sections();
        if (sections.size() != 6 || List.of(COMMAND, SERIES, ORDER, DELAYS).stream()
                .anyMatch(s -> sections.get(s).rows().size() != tracts.size())
                || sections.get(TRAINS).rows().size() != tracts.stream().filter(t -> t.trains() > 0).count()) {
            return null;
        }
        List<Card> on = new ArrayList<>();
        List<Card> off = new ArrayList<>();
        int withTrains = 0;
        for (int i = 0; i < tracts.size(); i++) {
            LegacyEditor.Tract tract = tracts.get(i);
            Map<String, Item> items = new LinkedHashMap<>();
            Map<String, ScreenView.Cell> cells = new LinkedHashMap<>();
            Map<String, String> headers = new LinkedHashMap<>();
            add(sections.get(COMMAND), i, cells, headers);
            add(sections.get(SERIES), i, cells, headers);
            if (tract.trains() > 0) {
                add(sections.get(TRAINS), withTrains++, cells, headers);
            }
            add(sections.get(ORDER), i, cells, headers);
            add(sections.get(DELAYS), i, cells, headers);

            String signal = cells.get("cdSignal").selected();
            String distribution = cells.get("distribution").selected();
            ScreenView.Cell trains = cells.remove("trains");
            boolean imported = trains != null && ConfAdapters.TractTrains.KEPT.equals(trains.selected());
            double mean = number(cells.get("mean").value());
            cells.forEach((property, cell) -> {
                Rule rule = rule(property);
                String idle = imported && rule.ofTheProcess() ? Messages.msg("editor.tracts.dimmed") : cell.idle();
                Map<String, String> titles = titles(property);
                String title = headers.get(property);
                String all = null;
                if (titles != null) {
                    title = titles.getOrDefault("std".equals(property) ? distribution : cells.get("modType").selected(), title);
                    Map<String, Object> json = new LinkedHashMap<>();
                    json.put("k", "std".equals(property) ? "distribution" : "modType");
                    json.put("v", titles);
                    json.put("tract", tract.label());
                    json.put("idle", idle);
                    all = JSON.writeValueAsString(json);
                    cell = cell.elsewhere(cell.name(), tract.label() + " — " + title, idle);
                } else if (!java.util.Objects.equals(idle, cell.idle())) {
                    cell = cell.elsewhere(cell.name(), cell.label(), idle);
                }
                items.put(property, new Item(cell, title, all, cell.equation(), rule.json(), rule.shows(signal, mean, distribution)));
            });
            List<Item> advanced = List.of(items.get("orderSeries"), items.get("synapticDelaySpread"));
            List<Item> command = new ArrayList<>(SIGNAL.stream().map(items::get).toList());
            command.add(2, items.get("rateSeries"));   // the points of a series come with the choice of it
            boolean open = items.get("orderSeries").shown() && !cells.get("orderSeries").value().isBlank()
                    || number(cells.get("synapticDelaySpread").value()) != 0;
            ScreenView.Cell active = cells.get("active");
            (active.checked() ? on : off).add(new Card(i, tract.key(), tract.label(),
                    whole.contains(tract.key().substring(tract.key().indexOf(':') + 1)), active,
                    PROCESS.stream().map(items::get).toList(), command, advanced, open, commands.get(i), trains, tract.trains()));
        }
        return new TractCards(List.copyOf(on), List.copyOf(off));
    }

    /** Every cell of the cards, for the test that none was left out of the form. */
    List<ScreenView.Cell> cells() {
        List<ScreenView.Cell> all = new ArrayList<>();
        java.util.stream.Stream.concat(on.stream(), off.stream()).forEach(c -> {
            all.add(c.active());
            if (c.trains() != null) {
                all.add(c.trains());
            }
            java.util.stream.Stream.of(c.process(), c.signal(), c.advanced()).flatMap(List::stream).map(Item::cell).forEach(all::add);
        });
        return all;
    }

    private static void add(ScreenView.Section section, int row, Map<String, ScreenView.Cell> cells, Map<String, String> headers) {
        List<ScreenView.Cell> of = section.rows().get(row).cells();
        for (int c = 0; c < of.size(); c++) {
            cells.put(property(of.get(c)), of.get(c));
            headers.put(property(of.get(c)), section.headers().get(c));
        }
    }

    /** The names of a field whose meaning depends on another one, by the value of that one; {@code null} for the others. */
    private static Map<String, String> titles(String property) {
        return switch (property) {
            case "std" -> Map.of("Gm", Messages.msg("editor.tracts.order"), "G", Messages.msg("editor.tracts.deviation"));
            case "amp" -> Map.of("ISI", Messages.msg("editor.tracts.peak.interval"), "rate", Messages.msg("editor.tracts.peak.rate"));
            default -> null;
        };
    }

    private static String property(ScreenView.Cell cell) {
        return cell.name().substring(cell.name().lastIndexOf('.') + 1);
    }

    /** A number of the page, which may be one that the save refused; not a number counts as a mean interval that is there. */
    private static double number(String value) {
        try {
            return (Double) Field.convert(value, double.class, Field.Kind.NUMBER);
        } catch (IllegalArgumentException e) {
            return Double.NaN;
        }
    }
}
