package br.remoto.web.editor;

import br.remoto.core.simulation.ReMoto;
import br.remoto.web.i18n.Messages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Every parameter of a scenario in one page, by functional block and not by screen, to be changed and
 * saved at once (issue #227).
 *
 * <p>Nothing about a parameter is written here: the fields are those of the screens of the editor, with
 * their names, units, limits, options and rule for a field that the engine does not read. This class
 * only says in which block each one goes, and takes a set of changes back to the screens they came from.
 *
 * <p>A field is known by its screen, the choice of each selector and its name in the form of the screen:
 * {@code motoneuron/MG/p1.i0.threshold1}. The name has the position of the item on the screen, so it
 * holds for the scenario the page was made from, and a save checks that this is still the one stored.
 *
 * @param topics  the blocks, in the order of the page
 * @param reasons why fields have no effect in this scenario, each once; a cell gives its place here
 * @param notice  the notice of the rule of the persistent calcium current (issue #222), or {@code null}
 */
public record AllParameters(List<Topic> topics, List<String> reasons, CalciumNotice notice) {

    /** The functional blocks, in the order of the page. */
    enum Block {
        SIMULATION, CELLS, STIMULATION, COMMAND, MOTONEURONS, INTERNEURONS, AFFERENTS, SYNAPSES, MUSCLE, EMG, ANKLE,
        RECORDING;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A functional block. */
    public record Topic(String id, String title, List<Place> places) {

        public int fields() {
            return places.stream().mapToInt(Place::fields).sum();
        }

        /** How many fields the engine reads in this scenario. */
        public int counting() {
            return places.stream().mapToInt(Place::counting).sum();
        }
    }

    /** What is of one pool in a block; without title, what is of the whole scenario. */
    public record Place(String id, String title, List<Group> groups) {

        int fields() {
            return (int) cells().size();
        }

        int counting() {
            return (int) cells().stream().filter(c -> c.idle() == null).count();
        }

        private List<ScreenView.Cell> cells() {
            return groups.stream().filter(g -> !g.fixed()).flatMap(g -> shown(g.section()).stream()).toList();
        }
    }

    /**
     * The fields of a section that are on the screen. A list leaves out a column with nothing to
     * choose in any row: the compartment of a synapse on an interneuron, which has only one.
     */
    static List<ScreenView.Cell> shown(ScreenView.Section section) {
        return section.rows().stream().filter(r -> !r.header()).flatMap(r -> section.layout() == ScreenView.Layout.LIST
                ? section.order().stream().map(i -> r.cells().get(i)) : r.cells().stream()).toList();
    }

    /**
     * A table of fields, as a screen has it, under the names that this page gives them.
     *
     * @param chosen the choice of the selectors of the screen, for the link that opens it there
     * @param fixed  no screen edits it ({@link LegacyScreens#onlyInTheFile}): shown, and not changed
     * @param note   what the asterisk of a column says at the foot of its screen, or which tracts stand for the whole
     *               descending command without a name that says it ({@link WholeCommand#noted}); {@code null} without one
     */
    public record Group(String title, ScreenView.Section section, String screen, String screenTitle,
                        Map<String, String> chosen, boolean fixed, String note) {

        /** The parameters of the address that opens the screen with this table. */
        public String query() {
            StringBuilder query = new StringBuilder("screen=").append(screen);
            chosen.forEach((name, value) -> query.append('&').append(name).append('=')
                    .append(java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8)));
            return query.toString();
        }
    }

    /** The order of the screens inside a block. */
    private static final List<String> SHOWN = List.of("start", "stimulation", "injectedCurrent", "network", "input",
            "motoneuron", "interneuron", "conductance", "sensory", "proprioceptors", "synapse", "markov", "dynamics",
            "motorunit", "musculotendon", "joint");

    /**
     * The order in which the changes go to the screens. It counts where the save of a screen looks at
     * what another one edits: the duration before the stimulus of a nerve, which makes it longer; the
     * number of neurons before which of them are recorded, and before the persistent sodium, whose
     * default follows it; the twitch on Muscles and EMG before Muscles and Tendons, which has it again.
     */
    static final List<String> APPLIED = List.of("start", "network", "input", "motoneuron", "interneuron", "conductance",
            "sensory", "proprioceptors", "synapse", "markov", "dynamics", "motorunit", "musculotendon", "joint",
            "injectedCurrent", "stimulation");

    /** The parameters of the scenario open in the editor, in the language of the request. */
    public static AllParameters of(LegacyEditor editor) {
        Map<Block, Map<String, List<Group>>> blocks = new EnumMap<>(Block.class);
        for (Block block : Block.values()) {
            blocks.put(block, new LinkedHashMap<>(Map.of("", new ArrayList<>())));
        }
        Map<String, String> titles = new LinkedHashMap<>();
        for (String screen : SHOWN) {
            for (ScreenVisit visit : ScreenVisit.of(editor, screen)) {
                for (int p = 0; p < visit.view().sections().size(); p++) {
                    if (!visit.shared(p) || visit.first()) {
                        String pool = visit.shared(p) ? "" : visit.chosen().getOrDefault("pool", "");
                        titles.computeIfAbsent(pool, AllParameters::placeTitle);
                        add(editor, visit, p, pool, blocks);
                    }
                }
            }
            editor.onlyInTheFile(screen).ifPresent(view -> view.sections().forEach(section -> {
                Block block = block(screen, "", "", "");
                blocks.get(block).get("").add(new Group(section.title(), named(section, "file/" + screen + "/", "",
                        r -> true, c -> null), screen, title(screen), Map.of(), true, null));
            }));
        }
        List<Topic> topics = new ArrayList<>();
        Set<String> reasons = new java.util.LinkedHashSet<>();
        blocks.forEach((block, byPool) -> {
            List<Place> places = byPool.entrySet().stream().filter(e -> !e.getValue().isEmpty())
                    .map(e -> new Place(block.id() + (e.getKey().isEmpty() ? "" : "-" + e.getKey()),
                            titles.get(e.getKey()), e.getValue()))
                    .toList();
            places.stream().flatMap(p -> p.cells().stream()).map(ScreenView.Cell::idle)
                    .filter(java.util.Objects::nonNull).forEach(reasons::add);
            topics.add(new Topic(block.id(), Messages.msg("editor.all.topic." + block.id()), places));
        });
        return new AllParameters(topics, List.copyOf(reasons), notice(editor));
    }

    /** One block of a screen goes to its functional block, or to two of them when its rows are of two. */
    private static void add(LegacyEditor editor, ScreenVisit visit, int p, String pool,
                            Map<Block, Map<String, List<Group>>> blocks) {
        String screen = visit.screen();
        ScreenView.Section section = visit.view().sections().get(p);
        String part = LegacyScreens.find(screen).orElseThrow().parts().get(p).title();
        // the pool is in the title of the place, and what a second selector chooses in that of the table
        String type = visit.shared(p) || visit.place().size() < 2 ? "" : visit.place().get(1);
        String title = (section.title() != null ? section.title() : visit.view().title())
                + (type.isEmpty() ? "" : " — " + type);
        String where = visit.shared(p) ? "" : String.join(", ", visit.place());
        String note = section.headers().stream().noneMatch(h -> h.contains("*")) ? null
                : visit.view().notes().stream().filter(n -> n.startsWith("*")).findFirst().orElse(null);
        if (screen.equals("input") && p == TractCards.COMMAND && !editor.wholeCommand().isEmpty()) {
            note = Messages.msg("editor.all.whole", String.join(", ", editor.wholeCommand()));
        }
        String below = note;
        java.util.function.Function<ScreenView.Row, String> absent = absent(editor, visit, p, section);
        for (Block block : Block.values()) {
            Predicate<ScreenView.Row> here = row -> row.header() || !repeated(screen, accessor(row))
                    && block == block(screen, part, pool, accessor(row));
            ScreenView.Section own = named(section, prefix(visit), where, here, absent);
            if (own.rows().stream().anyMatch(row -> !row.header())) {
                blocks.get(block).computeIfAbsent(pool, k -> new ArrayList<>())
                        .add(new Group(title, own, screen, visit.view().title(), visit.chosen(), false, below));
            }
        }
    }

    /** The functional block of a field. A screen that is new has to be put in one here. */
    private static Block block(String screen, String part, String pool, String accessor) {
        String of = part == null ? "" : part;
        return switch (screen) {
            case "start" -> Block.SIMULATION;
            case "stimulation" -> of.startsWith("The limb") ? Block.SIMULATION : Block.STIMULATION;
            case "injectedCurrent" -> Block.STIMULATION;
            case "network" -> Block.CELLS;
            case "input" -> Block.COMMAND;
            case "motoneuron" -> of.startsWith("Weight of the tracts") ? Block.COMMAND
                    : of.equals("Additional configuration") ? Block.RECORDING : Block.MOTONEURONS;
            case "interneuron" -> of.equals("Additional configuration") ? Block.RECORDING : Block.INTERNEURONS;
            case "conductance" -> pool.equals(ReMoto.IN_ext) || pool.equals(ReMoto.IN_flex) ? Block.INTERNEURONS
                    : Block.MOTONEURONS;
            case "sensory", "proprioceptors" -> Block.AFFERENTS;
            case "synapse", "markov", "dynamics" -> Block.SYNAPSES;
            case "motorunit" -> of.isEmpty() && accessor.equals("cdMuscleModel") || of.startsWith("Force")
                    || of.startsWith("Fatigue") ? Block.MUSCLE : Block.EMG;
            case "musculotendon" -> Block.MUSCLE;
            case "joint" -> Block.ANKLE;
            default -> throw new IllegalStateException("the screen " + screen + " is in no functional block");
        };
    }

    /**
     * Whether the row shows again a value that another screen edits: the peak and the time to the peak
     * of the second-order twitch are on Muscles and EMG and again on Muscles and Tendons. Two boxes for
     * one value would undo each other in a save. Those of the Raikova-Aladjov twitch are values of their
     * own, which only follow the others until they are given one.
     */
    private static boolean repeated(String screen, String accessor) {
        return screen.equals("musculotendon") && accessor.matches("(twitchTension|contractionTime)[12]");
    }

    /** Why the fields of a row have no effect: the cells they are of are off in the scenario. */
    private static java.util.function.Function<ScreenView.Row, String> absent(LegacyEditor editor, ScreenVisit visit,
                                                                              int p, ScreenView.Section section) {
        if (visit.shared(p)) {
            return row -> null;
        }
        String note = Messages.msg("editor.all.absent");
        String pool = visit.chosen().get("pool");
        if (visit.screen().equals("injectedCurrent")) {
            // a current that is off is what one comes here to turn on: only its cells can be missing
            Set<String> types = editor.presentTypes(pool);
            return row -> types.contains(row.label()) ? null : note;
        }
        if (visit.off()) {
            return row -> note;
        }
        if (visit.screen().equals("synapse") && p == 0) {
            List<Boolean> inPlace = editor.synapsesInPlace(pool);
            Set<ScreenView.Row> missing = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            int i = 0;
            for (ScreenView.Row row : section.rows()) {
                if (!row.header() && !inPlace.get(i++)) {
                    missing.add(row);
                }
            }
            return row -> missing.contains(row) ? Messages.msg("editor.all.absent.synapse") : null;
        }
        return row -> null;
    }

    /** The section with the rows that pass, and its fields under the names of this page. */
    private static ScreenView.Section named(ScreenView.Section section, String prefix, String where,
                                            Predicate<ScreenView.Row> here,
                                            java.util.function.Function<ScreenView.Row, String> absent) {
        // the types of cell of the network are the same in every pool, and only the heading of the
        // group says which: out of its table, in the list of what changes, the label has to say it
        Set<String> once = new HashSet<>();
        Set<String> twice = new HashSet<>();
        section.rows().forEach(row -> row.cells().stream().filter(c -> !once.add(c.label())).forEach(c -> twice.add(c.label())));
        String group = "";
        List<ScreenView.Row> rows = new ArrayList<>();
        for (ScreenView.Row row : section.rows()) {
            group = row.header() ? row.label() + " — " : group;
            if (!here.test(row)) {
                continue;
            }
            String missing = row.header() ? null : absent.apply(row);
            String heading = group;
            rows.add(new ScreenView.Row(plain(row.label()), row.header(), row.endsGroup(), row.cells().stream()
                    .map(c -> c.elsewhere(prefix + c.name(), (where.isEmpty() ? "" : where + ": ")
                            + (twice.contains(c.label()) ? heading : "") + withoutValue(plain(c.label())),
                            missing != null ? missing : c.idle()))
                    .toList()));
        }
        return new ScreenView.Section(section.title(), section.layout(), section.headers(), section.paired(), rows,
                section.order(), null, section.rowHeader());
    }

    /** The asterisk before some names of the original called a note that its screens no longer have. */
    private static String plain(String label) {
        return label.startsWith("* ") ? label.substring(2) : label;
    }

    /** The label of a field that is alone in its row or column has "Value" where the others have an item. */
    private static String withoutValue(String label) {
        String value = EditorTexts.t("Value");
        String without = label.startsWith(value + " — ") ? label.substring(value.length() + 3) : label;
        return without.endsWith(" — " + value) ? without.substring(0, without.length() - value.length() - 3) : without;
    }

    private static String prefix(ScreenVisit visit) {
        StringBuilder prefix = new StringBuilder(visit.screen()).append('/');
        visit.chosen().values().forEach(v -> prefix.append(v).append('/'));
        return prefix.toString();
    }

    private static String accessor(ScreenView.Row row) {
        return ScenarioParameters.accessor(row.cells().get(0));
    }

    private static String title(String screen) {
        return EditorTexts.t(LegacyScreens.find(screen).orElseThrow().title());
    }

    private static String placeTitle(String pool) {
        return switch (pool) {
            case "" -> "";
            case ReMoto.IN_ext, ReMoto.IN_flex -> Messages.msg("editor.network.card." + pool);
            default -> Messages.msg("editor.network.pool." + pool);
        };
    }

    private static CalciumNotice notice(LegacyEditor editor) {
        // its three fields are of the whole scenario, so they are here under the first pool
        ScreenVisit first = ScreenVisit.of(editor, "motoneuron").get(0);
        CalciumNotice notice = editor.calciumNotice(first.view());
        return notice == null ? null : new CalciumNotice(notice.shown(), prefix(first) + notice.model(),
                prefix(first) + notice.rule(), prefix(first) + notice.level(), notice.sustained());
    }

    /** Every table of the page. */
    public List<ScreenView.Section> sections() {
        return topics.stream().flatMap(t -> t.places().stream()).flatMap(p -> p.groups().stream()).map(Group::section).toList();
    }

    /** The cells of a row of the page with their fields, as HTML ({@link FieldHtml}). */
    public String cells(ScreenView.Section section, ScreenView.Row row, boolean fixed) {
        StringBuilder html = new StringBuilder();
        List<Integer> order = section.layout() == ScreenView.Layout.LIST ? section.order()
                : java.util.stream.IntStream.range(0, row.cells().size()).boxed().toList();
        for (int i : order) {
            ScreenView.Cell c = row.cells().get(i);
            html.append(c.span() > 1 ? "<td colspan=\"" + c.span() + "\">" : "<td>")
                    .append(FieldHtml.of(c, c.idle() == null ? null : reasons.indexOf(c.idle()), fixed)).append("</td>");
        }
        return html.toString();
    }

    /** The fields without effect, by name, with the place of each reason in {@link #reasons}. */
    public Map<String, Integer> idle() {
        Map<String, Integer> places = new java.util.HashMap<>();
        for (int i = 0; i < reasons.size(); i++) {
            places.put(reasons.get(i), i);
        }
        Map<String, Integer> idle = new LinkedHashMap<>();
        topics.stream().flatMap(t -> t.places().stream()).flatMap(p -> p.cells().stream())
                .filter(c -> c.idle() != null).forEach(c -> idle.put(c.name(), places.get(c.idle())));
        return idle;
    }

    /**
     * What a set of changes did on one screen under one choice of its selectors.
     *
     * @param where the names of what the selectors chose
     * @param form  the form that the screen received: the values changed, and every box that is ticked
     */
    public record Applied(String screen, Map<String, String> chosen, String where, Map<String, String> form) {
    }

    /**
     * Takes the changes to the screens they came from, in the order of {@link #APPLIED}, on the scenario
     * open in the editor. When any is refused the editor is left half changed, and must not be saved.
     *
     * @param changes the new values by the name of the field in this page; a box is "true" or "false"
     * @param refused receives why each refused value was refused, by the name of its field
     * @throws NoSuchElementException when the page has no such field
     */
    public static List<Applied> apply(LegacyEditor editor, Map<String, String> changes, Map<String, String> refused) {
        Map<String, Map<String, String>> byPlace = new LinkedHashMap<>();
        changes.forEach((id, value) -> {
            int name = id.lastIndexOf('/') + 1;
            byPlace.computeIfAbsent(id.substring(0, name), k -> new LinkedHashMap<>()).put(id.substring(name), value);
        });
        List<String> places = new ArrayList<>(byPlace.keySet());
        places.sort(Comparator.comparingInt(prefix -> APPLIED.indexOf(prefix.split("/", 2)[0])));
        List<Applied> applied = new ArrayList<>();
        for (String prefix : places) {
            applied.add(applyTo(editor, prefix, byPlace.get(prefix), refused));
        }
        return applied;
    }

    private static Applied applyTo(LegacyEditor editor, String prefix, Map<String, String> values,
                                   Map<String, String> refused) {
        String[] address = prefix.split("/");
        String screen = address[0];
        String any = prefix + values.keySet().iterator().next();
        if (!APPLIED.contains(screen)) {
            throw unknown(any);
        }
        List<LegacyScreen.SelectorDef> selectors = LegacyScreens.find(screen).orElseThrow().selectors();
        if (address.length != selectors.size() + 1) {
            throw unknown(any);
        }
        Map<String, String> chosen = new LinkedHashMap<>();
        for (int i = 0; i < selectors.size(); i++) {
            chosen.put(selectors.get(i).name(), address[i + 1]);
        }
        ScreenView view = editor.view(screen, chosen);
        if (view.selectors().stream().anyMatch(s -> !s.selected().equals(chosen.get(s.name())))) {
            throw unknown(any);
        }
        // the screen reads a box that is not in the form as not ticked: the ticked ones all go
        Map<String, String> form = new LinkedHashMap<>();
        Map<String, ScreenView.Cell> cells = new LinkedHashMap<>();
        view.sections().stream().flatMap(s -> shown(s).stream()).forEach(c -> {
            cells.put(c.name(), c);
            if (c.kind() == Field.Kind.BOOLEAN && c.checked()) {
                form.put(c.name(), "true");
            }
        });
        values.forEach((name, value) -> {
            ScreenView.Cell cell = cells.get(name);
            if (cell == null || value == null || repeated(screen, ScenarioParameters.accessor(cell))) {
                throw unknown(prefix + name);
            }
            if (cell.kind() == Field.Kind.BOOLEAN && !"true".equals(value)) {
                form.remove(name);
            } else {
                form.put(name, value);
            }
        });
        String where = String.join(", ", ScreenVisit.place(view));
        editor.refusals(screen, chosen, form).forEach((name, why) ->
                refused.put(prefix + name, (where.isEmpty() ? "" : where + ": ") + withoutValue(plain(why))));
        return new Applied(screen, chosen, where, form);
    }

    private static NoSuchElementException unknown(String id) {
        return new NoSuchElementException(Messages.msg("editor.all.unknown", id));
    }

    /** The fields that say which neurons are recorded: the only ones that a change of another block resets. */
    public List<ScreenView.Cell> recorded() {
        return topics.stream().filter(t -> t.id().equals(Block.RECORDING.id())).flatMap(t -> t.places().stream())
                .flatMap(p -> p.cells().stream()).toList();
    }

    /** The names of every field of the page, to check that each is there once. */
    Set<String> names() {
        Set<String> names = new HashSet<>();
        topics.stream().flatMap(t -> t.places().stream()).flatMap(p -> p.cells().stream()).forEach(c -> {
            if (!names.add(c.name())) {
                throw new IllegalStateException("twice in the page: " + c.name());
            }
        });
        return names;
    }
}
