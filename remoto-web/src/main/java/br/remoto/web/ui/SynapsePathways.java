package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.web.editor.EditorTexts;
import br.remoto.web.editor.WholeCommand;
import br.remoto.web.i18n.Messages;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The pathways of a scenario, drawn on the screen "Synapses - connections" (request of 03/12/2026): the
 * groups of cells that exist in three columns (inputs, interneurons, motoneurons) and one arrow for
 * each pair of groups the table connects.
 *
 * <p>An arrow is {@link Edge#on() on} when the engine makes that synapse, by the rules of
 * SynapsesFactory: the row is ACTIVE with a GMAX other than zero, both groups exist, and the
 * connectivity passes the bar of the pair (above zero for the afferents, at least 1% for the tracts
 * and the interneurons, above 1% between Renshaw cells and motoneurons). Only the pairs the factory
 * goes through count (a tract onto the Renshaw cells since 4.4, issue #78), and the noise sources
 * have no place in the figure. A row between two groups that exist that the
 * engine leaves out (inactive, or below the bar) is an arrow off, which the figure draws light.
 * The three kinds of motoneuron (S, FR, FF) of a pool are one box.
 */
public final class SynapsePathways {

    /**
     * A box: {@code id} is "MN SOL", "AF Ia SOL", "IN IaIn IN_ext" or "TR CM_ext". A tract is labeled
     * as on the screen of descending commands and in the table of this one ("ExcINs ext" for the
     * row code RBE_ext), and {@code title} is its complete name; empty for the other boxes.
     */
    public record Node(String id, String label, String kind, double x, double y, String title) {
        public static final double W = 104, H = 22;

        public double cy() {
            return y + H / 2;
        }
    }

    /**
     * An arrow from one box to another, with its path, the width of its line (the largest
     * connectivity of its rows), its sign and the rows that make it, one line each.
     */
    public record Edge(String pre, String post, String preLabel, String postLabel, String path,
                       boolean excitatory, boolean on, double width, String detail, String pool) {
        /** The rows of the arrow, under its first line in the tooltip. */
        public String lines() {
            return "\n" + detail;
        }
    }

    /** The heading of a column and where it is centered. */
    public record Column(String key, double x) {
    }

    /** The whole figure; {@code empty()} when the scenario has no table to draw from. */
    public record Figure(List<Column> columns, List<Node> nodes, List<Edge> edges, double width, double height) {
        public boolean empty() {
            return nodes.isEmpty();
        }

        public boolean anyOff() {
            return edges.stream().anyMatch(e -> !e.on());
        }
    }

    static final double[] COLUMN_X = {12, 300, 588};
    static final double WIDTH = 704, TOP = 34, STEP = 30, GROUP_GAP = 10;

    private static final List<String> NUCLEI = List.of("SOL", "MG", "LG", "TA");
    private static final List<String> AFFERENTS = List.of("Ia", "II", "Ib");
    private static final List<String> INTERNEURON_TYPES = List.of("IaIn", "IbIn", "gII", "RC");

    private SynapsePathways() {
    }

    public static Figure of(Scenario scenario) {
        if (!Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault()) || scenario.legacy() == null) {
            return new Figure(List.of(), List.of(), List.of(), WIDTH, 0);
        }
        return of(LegacyJson.toConfig(scenario.legacy()));
    }

    /** A synapse row read as the engine reads it. */
    record Synapse(String preNucleus, String preCategory, String preType, String postNucleus,
                   String postCategory, String postType, boolean active, double gmax, double reversal,
                   double connectivity, double delay) {

        /** Whether SynapsesFactory goes through this pair at all. */
        boolean read() {
            String post = postCategory + " " + postType;
            boolean toMn = "MN".equals(postCategory);
            boolean toIn = "IN".equals(postCategory) && !"RC".equals(postType);
            return switch (preCategory) {
                case "AF" -> switch (preType) {
                    case "Ia", "II" -> toMn || post.equals("IN IaIn") || post.equals("IN gII");
                    case "Ib" -> toMn || post.equals("IN IbIn");
                    default -> false;
                };
                // onto the Renshaw cells too since 4.4 (engine trc1, issue #78)
                case "TR" -> toMn || toIn || post.equals("IN RC");
                case "IN" -> toMn || toIn;
                case "MN" -> post.equals("IN RC");
                default -> false;
            };
        }

        /** Whether the connectivity passes the bar of the pair. */
        boolean passes() {
            double p = connectivity / 100.0;
            if ("AF".equals(preCategory)) {
                return p > 0;
            }
            boolean renshawLoop = "IN".equals(preCategory) && "RC".equals(preType) && "MN".equals(postCategory)
                    || "MN".equals(preCategory);
            return renshawLoop ? p > 0.01 : p >= 0.01;
        }

        String preGroup() {
            return preNucleus + " " + preCategory + " " + preType;
        }

        String postGroup() {
            return postNucleus + " " + postCategory + " " + postType;
        }
    }

    static List<Synapse> synapses(LegacyConfig config) {
        List<Synapse> out = new ArrayList<>();
        for (Map<String, Object> r : ModelPresence.rows(config, "CONDUCTANCE_TYPE")) {
            String code = ModelPresence.text(r.get("CD_CONDUCTANCE_TYPE"));   // "AF Ia-MN S"
            int dash = code.indexOf('-');
            if (dash < 0) {
                continue;
            }
            String[] pre = code.substring(0, dash).split(" ", 2);
            String[] post = code.substring(dash + 1).split(" ", 2);
            if (pre.length < 2 || post.length < 2) {
                continue;
            }
            out.add(new Synapse(ModelPresence.text(r.get("CD_NUCLEUS_PRE")), pre[0], pre[1],
                    ModelPresence.text(r.get("CD_NUCLEUS")), post[0], post[1],
                    ModelPresence.flag(r.get("ACTIVE")), ModelPresence.number(r.get("GMAX")),
                    ModelPresence.number(r.get("E")), ModelPresence.number(r.get("CONNECTIVITY")),
                    ModelPresence.number(r.get("DELAY"))));
        }
        return out;
    }

    /** The groups that exist: "SOL MN S", "IN_ext IN IaIn", "DT TR CM_ext". */
    static Set<String> groups(LegacyConfig config) {
        Set<String> groups = new TreeSet<>();
        for (Map<String, Object> r : ModelPresence.rows(config, "NEURON_TYPE")) {
            if (ModelPresence.flag(r.get("ACTIVE")) && ModelPresence.number(r.get("QUANTITY")) > 0) {
                groups.add(ModelPresence.text(r.get("CD_NUCLEUS")) + " " + ModelPresence.text(r.get("CD_CATEGORY"))
                        + " " + ModelPresence.text(r.get("CD_NEURON_TYPE")));
            }
        }
        return groups;
    }

    /** Whether the engine makes the synapses of this row. */
    static boolean makes(Synapse s, Set<String> groups) {
        return s.read() && s.active() && s.gmax() != 0 && s.passes()
                && groups.contains(s.preGroup()) && groups.contains(s.postGroup());
    }

    /** The box of a group: the kinds of motoneuron of a pool share one. */
    private static String box(String nucleus, String category, String type) {
        return switch (category) {
            case "MN" -> "MN " + nucleus;
            case "AF" -> "AF " + type + " " + nucleus;
            case "IN" -> "IN " + type + " " + nucleus;
            default -> category + " " + type;
        };
    }

    static Figure of(LegacyConfig config) {
        Set<String> groups = groups(config);

        // the boxes, column by column, in a fixed order
        List<List<String[]>> columns = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Set<String> tracts = new TreeSet<>();
        Set<String> nucleiWithAfferents = new TreeSet<>();
        Set<String> interneuronNuclei = new TreeSet<>();
        Set<String> pools = new TreeSet<>();
        for (String g : groups) {
            String[] p = g.split(" ", 3);
            switch (p[1]) {
                case "TR" -> tracts.add(p[2]);
                case "AF" -> nucleiWithAfferents.add(p[0]);
                case "IN" -> interneuronNuclei.add(p[0]);
                case "MN" -> pools.add(p[0]);
                default -> { }
            }
        }
        List<String> boxGroup = new ArrayList<>();   // which boxes start a new group (a gap above)
        Map<String, String> names = WholeCommand.names(config);
        Set<String> noted = WholeCommand.noted(config);
        for (String t : tracts) {
            String name = EditorTexts.t(names.getOrDefault(t, NeuronVO.convertName(t, true)));
            columns.get(0).add(new String[] {box("DT", "TR", t), NeuronVO.convertName(t, false).replace('_', ' '),
                    "tr", noted.contains(t) ? name + ": " + Messages.msg("editor.tracts.whole") : name});
        }
        boolean first = !tracts.isEmpty();
        for (String n : ordered(nucleiWithAfferents, NUCLEI)) {
            boolean startsGroup = first;
            for (String a : AFFERENTS) {
                if (groups.contains(n + " AF " + a)) {
                    String id = box(n, "AF", a);
                    columns.get(0).add(new String[] {id, a + " " + n, "af-" + a.toLowerCase(Locale.ROOT)});
                    if (startsGroup) {
                        boxGroup.add(id);
                        startsGroup = false;
                    }
                }
            }
            first = true;
        }
        first = false;
        for (String n : interneuronNuclei) {
            boolean startsGroup = first;
            for (String t : INTERNEURON_TYPES) {
                if (groups.contains(n + " IN " + t)) {
                    String id = box(n, "IN", t);
                    columns.get(1).add(new String[] {id, t + " " + n.replace("IN_", ""), "in"});
                    if (startsGroup) {
                        boxGroup.add(id);
                        startsGroup = false;
                    }
                }
            }
            first = true;
        }
        for (String n : ordered(pools, NUCLEI)) {
            columns.get(2).add(new String[] {box(n, "MN", ""), "MN " + n, "mn"});
        }

        // each column centered on the tallest
        double[] heights = new double[3];
        for (int c = 0; c < 3; c++) {
            for (String[] b : columns.get(c)) {
                heights[c] += STEP + (boxGroup.contains(b[0]) ? GROUP_GAP : 0);
            }
        }
        double tallest = Math.max(heights[0], Math.max(heights[1], heights[2]));
        Map<String, Node> nodes = new LinkedHashMap<>();
        for (int c = 0; c < 3; c++) {
            double y = TOP + (tallest - heights[c]) / 2;
            for (String[] b : columns.get(c)) {
                if (boxGroup.contains(b[0])) {
                    y += GROUP_GAP;
                }
                nodes.put(b[0], new Node(b[0], b[1], b[2], COLUMN_X[c], y, b.length > 3 ? b[3] : ""));
                y += STEP;
            }
        }

        // the arrows, one per pair of boxes, from the rows the engine reads
        Map<String, List<Synapse>> rowsOf = new LinkedHashMap<>();
        Map<String, Boolean> onOf = new HashMap<>();
        for (Synapse s : synapses(config)) {
            if (!s.read() || !groups.contains(s.preGroup()) || !groups.contains(s.postGroup())) {
                continue;
            }
            String key = box(s.preNucleus(), s.preCategory(), s.preType()) + ">"
                    + box(s.postNucleus(), s.postCategory(), s.postType());
            rowsOf.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
            onOf.merge(key, makes(s, groups), Boolean::logicalOr);
        }
        List<Edge> edges = new ArrayList<>();
        Map<String, Integer> loopsAt = new HashMap<>();
        for (Map.Entry<String, List<Synapse>> e : rowsOf.entrySet()) {
            String[] ends = e.getKey().split(">");
            Node a = nodes.get(ends[0]);
            Node b = nodes.get(ends[1]);
            if (a == null || b == null) {
                continue;
            }
            boolean on = onOf.get(e.getKey());
            List<Synapse> rows = e.getValue();
            List<Synapse> counted = on ? rows.stream().filter(s -> makes(s, groups)).toList() : rows;
            double connectivity = counted.stream().mapToDouble(Synapse::connectivity).max().orElse(0);
            boolean excitatory = counted.get(0).reversal() > 0;
            StringBuilder detail = new StringBuilder();
            for (Synapse s : rows) {
                if (detail.length() > 0) {
                    detail.append('\n');
                }
                String side = "MN".equals(s.postCategory()) ? s.postType()
                        : "MN".equals(s.preCategory()) ? s.preType() : "";
                detail.append(side.isEmpty() ? "" : side + ": ")
                        .append(String.format(Locale.ROOT, "%s%% · %s nS · %s ms", plain(s.connectivity()),
                                plain(s.gmax()), plain(s.delay())))
                        .append(makes(s, groups) ? "" : " · ✕");
            }
            int column = column(a), target = column(b);
            String path;
            if (column < target) {
                path = forward(a, b);
            } else if (column > target) {
                path = backward(a, b);
            } else {
                int n = loopsAt.merge(a.id(), 1, Integer::sum);
                path = side(a, b, n);
            }
            edges.add(new Edge(a.id(), b.id(), a.label(), b.label(), path, excitatory, on,
                    1 + 2.5 * Math.min(connectivity, 100) / 100, detail.toString(),
                    rows.get(0).postNucleus()));
        }
        // the arrows off under the ones on
        edges.sort((x, y) -> Boolean.compare(x.on(), y.on()));

        List<Column> heads = List.of(new Column("editor.pathways.col.inputs", COLUMN_X[0] + Node.W / 2),
                new Column("editor.pathways.col.interneurons", COLUMN_X[1] + Node.W / 2),
                new Column("editor.pathways.col.motoneurons", COLUMN_X[2] + Node.W / 2));
        return new Figure(heads, List.copyOf(nodes.values()), List.copyOf(edges), WIDTH,
                nodes.isEmpty() ? 0 : TOP + tallest + 16);
    }

    private static int column(Node n) {
        return n.x() == COLUMN_X[0] ? 0 : n.x() == COLUMN_X[1] ? 1 : 2;
    }

    private static String forward(Node a, Node b) {
        double x1 = a.x() + Node.W, y1 = a.cy(), x2 = b.x() - 6, y2 = b.cy();
        double mid = (x2 - x1) / 2;
        return String.format(Locale.ROOT, "M%.1f %.1fC%.1f %.1f %.1f %.1f %.1f %.1f",
                x1, y1, x1 + mid, y1, x2 - mid, y2, x2, y2);
    }

    /** Motoneurons onto Renshaw cells: bowed below the arrows that go the other way. */
    private static String backward(Node a, Node b) {
        double x1 = a.x(), y1 = a.cy() + 5, x2 = b.x() + Node.W + 6, y2 = b.cy() + 5;
        return String.format(Locale.ROOT, "M%.1f %.1fC%.1f %.1f %.1f %.1f %.1f %.1f",
                x1, y1, x1 - 70, y1 + 26, x2 + 70, y2 + 26, x2, y2);
    }

    /** Within a column (interneurons onto interneurons): an arc on the right of the boxes. */
    private static String side(Node a, Node b, int n) {
        double x = a.x() + Node.W, bulge = 26 + 10 * n;
        if (a == b) {
            return String.format(Locale.ROOT, "M%.1f %.1fC%.1f %.1f %.1f %.1f %.1f %.1f",
                    x, a.cy() - 4, x + bulge, a.cy() - 20, x + bulge, a.cy() + 20, x + 6, a.cy() + 4);
        }
        return String.format(Locale.ROOT, "M%.1f %.1fC%.1f %.1f %.1f %.1f %.1f %.1f",
                x, a.cy() - 3, x + bulge, a.cy(), x + bulge, b.cy(), x + 6, b.cy() + 3);
    }

    private static List<String> ordered(Set<String> present, List<String> order) {
        List<String> out = new ArrayList<>();
        for (String n : order) {
            if (present.contains(n)) {
                out.add(n);
            }
        }
        for (String n : present) {
            if (!out.contains(n)) {
                out.add(n);
            }
        }
        return out;
    }

    /**
     * A number of the detail of a line, in the decimal mark of the page: the Portuguese editor said
     * "0.5 nS" next to a figure that writes "0,5" (issue #72, details).
     */
    private static String plain(double v) {
        String s = v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
        return s.replace('.', java.text.DecimalFormatSymbols.getInstance(
                org.springframework.context.i18n.LocaleContextHolder.getLocale()).getDecimalSeparator());
    }
}
