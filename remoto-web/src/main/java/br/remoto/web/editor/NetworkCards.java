package br.remoto.web.editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The screen Neural Elements drawn as four cards (request of 03/12/2026: one long list, pool after
 * pool, hid what was on): the motoneurons of every pool in one grid, the sensory afferents of every
 * muscle in another, and the interneurons of each side in a card of their own.
 *
 * <p>Only the page changes. The cells are those of the list of the screen, with the same names, so
 * a save writes exactly what the list wrote, and the order in which the golden masters walk the
 * screen ({@link LegacyEditor#view}) is untouched.
 */
public record NetworkCards(Card motoneurons, Card afferents, List<Card> interneurons) {

    /** The cards in the order of the page. */
    public List<Card> cards() {
        List<Card> all = new ArrayList<>(List.of(motoneurons, afferents));
        all.addAll(interneurons);
        return all;
    }

    /** The checkbox and the quantity of one cell type, or {@code null} where the pool has none. */
    public record Slot(ScreenView.Cell active, ScreenView.Cell quantity) {
    }

    /** A column of a grid: the code ("S", "Ia") and what it is ("slow, fatigue resistant"). */
    public record Column(String code, String note) {
        /** The key of what it is, in full ({@link ParameterHelp}). */
        public String help() {
            return ParameterHelp.code(code);
        }
    }

    /** A line: a pool (grid, {@code nucleus} set) or a type of interneuron (list, {@code label} set). */
    public record Line(String nucleus, String label, List<Slot> slots) {
        /** The key of what a type of interneuron is, in full, or {@code null} for a pool. */
        public String help() {
            return ParameterHelp.code(label);
        }
    }

    /** {@code titleKey} is a message key; {@code columns} is empty for a list. */
    public record Card(String titleKey, List<Column> columns, List<Line> lines) {
        public boolean grid() {
            return !columns.isEmpty();
        }

        public boolean empty() {
            return lines.isEmpty();
        }
    }

    private static final List<String> MN_TYPES = List.of("S", "FR", "FF");
    private static final List<String> AF_TYPES = List.of("Ia", "Ib", "II");

    /**
     * @param list the first section of the screen, as {@link LegacyEditor#view} gives it
     * @param keys {@link LegacyEditor#networkKeys}, item by item
     * @return {@code null} when the list is not what the cards expect: the page keeps the list
     */
    public static NetworkCards of(ScreenView.Section list, List<String[]> keys) {
        Map<String, Map<String, Slot>> mn = new LinkedHashMap<>();
        Map<String, Map<String, Slot>> af = new LinkedHashMap<>();
        Map<String, List<Line>> in = new LinkedHashMap<>();
        Map<String, String> notes = new LinkedHashMap<>();
        for (ScreenView.Row row : list.rows()) {
            if (row.header()) {
                continue;
            }
            if (row.cells().size() != 2) {
                return null;
            }
            int item = index(row.cells().get(0).name());
            if (item < 0 || item >= keys.size()) {
                return null;
            }
            String[] k = keys.get(item);
            Slot slot = new Slot(row.cells().get(0), row.cells().get(1));
            String label = row.label();
            int dash = label.indexOf(" — ");
            notes.putIfAbsent(k[1] + " " + k[2], dash < 0 ? "" : label.substring(dash + 3));
            if ("MN".equals(k[1]) && !MN_TYPES.contains(k[2]) || "AF".equals(k[1]) && !AF_TYPES.contains(k[2])) {
                return null;   // a type the grid has no column for would leave the form without its field
            }
            switch (k[1]) {
                case "MN" -> mn.computeIfAbsent(k[0], x -> new LinkedHashMap<>()).put(k[2], slot);
                case "AF" -> af.computeIfAbsent(k[0], x -> new LinkedHashMap<>()).put(k[2], slot);
                case "IN" -> in.computeIfAbsent(k[0], x -> new ArrayList<>()).add(new Line(null, label, List.of(slot)));
                default -> {
                    return null;
                }
            }
        }
        List<Card> sides = new ArrayList<>();
        for (Map.Entry<String, List<Line>> e : in.entrySet()) {
            sides.add(new Card("editor.network.card." + e.getKey(), List.of(), e.getValue()));
        }
        return new NetworkCards(grid("editor.network.card.MN", "MN", MN_TYPES, mn, notes),
                grid("editor.network.card.AF", "AF", AF_TYPES, af, notes), sides);
    }

    private static Card grid(String title, String category, List<String> types,
                             Map<String, Map<String, Slot>> pools, Map<String, String> notes) {
        List<Column> columns = new ArrayList<>();
        for (String t : types) {
            columns.add(new Column(t, notes.getOrDefault(category + " " + t, "")));
        }
        List<Line> lines = new ArrayList<>();
        for (Map.Entry<String, Map<String, Slot>> e : pools.entrySet()) {
            List<Slot> slots = new ArrayList<>();
            for (String t : types) {
                slots.add(e.getValue().get(t));
            }
            lines.add(new Line(e.getKey(), null, slots));
        }
        return new Card(title, columns, lines);
    }

    /** The item of a field name, "p0.i12.active" → 12 (also for {@link SynapseCards}). */
    static int index(String name) {
        String[] parts = name.split("\\.");
        if (parts.length < 3 || !parts[1].startsWith("i")) {
            return -1;
        }
        try {
            return Integer.parseInt(parts[1].substring(1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
