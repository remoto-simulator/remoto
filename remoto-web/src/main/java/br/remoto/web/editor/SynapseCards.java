package br.remoto.web.editor;

import br.remoto.core.simulation.ReMoto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The list of Synapses - connections drawn as cards by origin (requests of 06/12/2026): the
 * descending tracts first, then the afferents, the interneurons, the motoneurons and the noise; in
 * each card the synapses on the dendrite come before those on the soma, where the current that the
 * dendrite gathers goes to start the spike.
 *
 * <p>Only the page changes. The rows are those of the list of the screen, with the same cells and
 * names, so a save writes what the list wrote, and the order in which the golden masters walk the
 * screen ({@link LegacyEditor#view}) is untouched: there the list keeps the order of the original
 * site ({@code ConductanceVO.compareTo}, the soma first).
 */
public record SynapseCards(List<Card> cards) {

    /**
     * What the cards need of one synapse of the list.
     *
     * @param origin      the category of the cell it comes from: {@link ReMoto#TR}, {@link ReMoto#AF},
     *                    {@link ReMoto#IN}, {@link ReMoto#MN} or {@link ReMoto#Noise}
     * @param compartment where it lands on the target cell, as stored: "D", "S" or {@code null} (an
     *                    interneuron, which has a single compartment)
     * @param group       the title of the compartment, in the language of the request
     */
    public record Key(String origin, String compartment, String group) {
    }

    /** The rows of a card that land on one compartment, under its title ({@code null}: no title). */
    public record Part(String title, List<ScreenView.Row> rows) {
    }

    /** {@code titleKey} is a message key. */
    public record Card(String titleKey, List<Part> parts) {
    }

    private static final List<String> ORIGINS = List.of(ReMoto.TR, ReMoto.AF, ReMoto.IN, ReMoto.MN, ReMoto.Noise);

    /**
     * @param list the first section of the screen, as {@link LegacyEditor#view} gives it
     * @param keys {@link LegacyEditor#synapseKeys}, item by item
     * @return {@code null} when the list is empty or not what the cards expect: the page keeps the
     *         list
     */
    public static SynapseCards of(ScreenView.Section list, List<Key> keys) {
        // origin → rank of the compartment (dendrite, soma, single) → rows, in the order of the list
        Map<String, TreeMap<Integer, Part>> byOrigin = new LinkedHashMap<>();
        ORIGINS.forEach(o -> byOrigin.put(o, new TreeMap<>()));
        boolean titled = list.groupProperty() != null;
        int rows = 0;
        for (ScreenView.Row row : list.rows()) {
            if (row.header()) {
                continue;
            }
            if (row.cells().isEmpty()) {
                return null;
            }
            int item = NetworkCards.index(row.cells().get(0).name());
            if (item < 0 || item >= keys.size()) {
                return null;
            }
            Key key = keys.get(item);
            TreeMap<Integer, Part> parts = byOrigin.get(key.origin());
            if (parts == null) {
                return null; // an origin with no card would leave the form without its fields
            }
            parts.computeIfAbsent(rank(key.compartment()),
                    r -> new Part(titled ? key.group() : null, new ArrayList<>())).rows().add(row);
            rows++;
        }
        if (rows == 0) {
            return null;
        }
        List<Card> cards = new ArrayList<>();
        byOrigin.forEach((origin, parts) -> {
            if (!parts.isEmpty()) {
                cards.add(new Card("editor.synapse.card." + origin, List.copyOf(parts.values())));
            }
        });
        return new SynapseCards(cards);
    }

    private static int rank(String compartment) {
        if (ReMoto.dendriteCompartment.equals(compartment)) {
            return 0;
        }
        return ReMoto.somaCompartment.equals(compartment) ? 1 : 2;
    }
}
