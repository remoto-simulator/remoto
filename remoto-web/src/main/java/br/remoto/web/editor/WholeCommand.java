package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacySettings;
import br.remoto.core.simulation.setup.NeuronVO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The tracts {@code CM_ext} and {@code CM_flex} whose axons stand for the whole descending command (issue #239): the original
 * calls them "Direct corticomotor", and the calibrated profile of the ankle gives them, from version 3, more axons than the
 * direct connections from the cortex can explain (issue #230; sections 26.4 and 37.10 of the model notes). The screens call
 * them the descending command of their muscles ({@link #names}, issue #274).
 *
 * <p>A saved scenario has the values of a profile and not its name, so the two marks are read from the values:
 * <ol>
 *   <li>the weight of the tracts by the size of the motoneuron ({@code tractSizeWeight}), which is of the calibrated
 *       scenarios: the legacy ones do not have it, and keep the name of the original alone, even those where each motoneuron
 *       receives 400 axons;</li>
 *   <li>more than {@link #MOST_DIRECT_AXONS} axons on each motoneuron of that pool. Version 3 gives 360, and versions 1 and 2
 *       gave 120 and 80.</li>
 * </ol>
 * Nothing is compared with the 1200 and 1800 axons of the profile: who changes them keeps the name while it is true, and who
 * writes 1200 axons in a legacy scenario does not get it.
 *
 * <p>The name says the muscles that the tract is the command of: the triceps surae for {@code CM_ext} and the tibialis
 * anterior for {@code CM_flex}. {@code CM_ext} has it also where only the soleus is connected, so that the name does not change
 * when a synapse is turned off. Where each muscle of the triceps surae has a tract of its own, as in the scenarios of the
 * coherence, the name says the muscle that the tract reaches, and the indirect tracts of the extensors have it too, by the same
 * two marks. In any other case the name could say something wrong, such as a tract that also reaches a muscle of the other side,
 * and the one of the original stays: in {@code CM_ext} and {@code CM_flex} with a note beside it ({@link #noted}), and in an
 * indirect tract alone, since it says already that the command is not direct.
 */
public final class WholeCommand {

    /** The most axons with a direct connection from the cortex that the sources give to a motoneuron (section 26.4). */
    static final int MOST_DIRECT_AXONS = 140;

    /** What a tract is the command of: the pools of those muscles, and its name in English ({@code editor-pt.properties} has the other). */
    private record Command(Set<String> pools, String name) {
    }

    private static final Map<String, Command> COMMANDS = Map.of(
            "CM_ext", new Command(Set.of("SOL", "MG", "LG"), "Descending command of the triceps surae (CM_ext)"),
            "CM_flex", new Command(Set.of("TA"), "Descending command of the tibialis anterior (CM_flex)"));

    /** The muscles of the triceps surae, by their pools, and the tracts that can be the command of one of them. */
    private static final Map<String, String> MUSCLES = Map.of("SOL", "soleus", "MG", "medial gastrocnemius", "LG", "lateral gastrocnemius");
    private static final Set<String> OF_ONE_MUSCLE = Set.of("CM_ext", "RBE_ext", "RBI_ext");

    private WholeCommand() {
    }

    /** The codes of those two tracts in a scenario, on or off; empty in a legacy one. */
    public static Set<String> tracts(LegacyConfig config) {
        return whole(config, COMMANDS.keySet());
    }

    /** Which of some tracts have the two marks. */
    private static Set<String> whole(LegacyConfig config, Set<String> tracts) {
        Set<String> whole = new TreeSet<>();
        if (!(config.settings().get(LegacySettings.TRACT_SIZE_WEIGHT) instanceof Map<?, ?> weights)) {
            return whole;
        }
        Map<String, Double> axons = new HashMap<>();
        for (Map<String, Object> type : rows(config, "NEURON_TYPE")) {
            if ("DT".equals(type.get("CD_NUCLEUS"))) {
                axons.put(String.valueOf(type.get("CD_NEURON_TYPE")), number(type.get("QUANTITY")));
            }
        }
        for (Map<String, Object> synapse : rows(config, "CONDUCTANCE_TYPE")) {
            for (String tract : tracts) {
                if (onMotoneurons(synapse, tract)
                        && number(weights.get(synapse.get("CD_NUCLEUS"))) > 0
                        // above 100% every axon reaches the motoneuron, as in the engine
                        && axons.getOrDefault(tract, 0.0) * Math.min(number(synapse.get("CONNECTIVITY")), 100) / 100
                        > MOST_DIRECT_AXONS) {
                    whole.add(tract);
                }
            }
        }
        return whole;
    }

    /**
     * The name of a tract by its code, in English: the descending command of its muscles. A tract that is not here keeps the
     * name of the original.
     */
    public static Map<String, String> names(LegacyConfig config) {
        Map<String, String> names = new TreeMap<>();
        Map<String, Set<String>> reached = new HashMap<>();
        for (Map<String, Object> synapse : rows(config, "CONDUCTANCE_TYPE")) {
            String type = String.valueOf(synapse.get("CD_CONDUCTANCE_TYPE"));
            if (type.startsWith("TR ") && type.contains("-MN ") && on(synapse)) {
                reached.computeIfAbsent(type.substring(3, type.indexOf("-MN ")), t -> new TreeSet<>())
                        .add(String.valueOf(synapse.get("CD_NUCLEUS")));
            }
        }
        Set<String> on = new TreeSet<>();
        for (Map<String, Object> type : rows(config, "NEURON_TYPE")) {
            if ("DT".equals(type.get("CD_NUCLEUS")) && active(type)) {
                on.add(String.valueOf(type.get("CD_NEURON_TYPE")));
            }
        }
        Set<String> candidates = new TreeSet<>(COMMANDS.keySet());
        candidates.addAll(OF_ONE_MUSCLE);
        for (String tract : whole(config, candidates)) {
            Set<String> own = reached.getOrDefault(tract, Set.of());
            Set<String> ofOthers = new TreeSet<>();
            on.stream().filter(other -> !other.equals(tract)).forEach(other -> ofOthers.addAll(reached.getOrDefault(other, Set.of())));
            Command command = COMMANDS.get(tract);
            if (OF_ONE_MUSCLE.contains(tract) && own.size() == 1 && eachHasItsOwn(own, ofOthers)) {
                names.put(tract, ofOne(own.iterator().next(), tract));
            } else if (command != null && command.pools().containsAll(own)
                    && command.pools().stream().allMatch(pool -> own.contains(pool) || !ofOthers.contains(pool))) {
                names.put(tract, command.name());
            }
        }
        return names;
    }

    /**
     * Whether each muscle of the triceps surae has a tract of its own, with its name: the code after the name, which speaks of
     * interneurons that excite or inhibit in the indirect tracts, then needs a sentence (issue #276). One name of a muscle is not
     * enough, since the other two can share a tract.
     */
    public static boolean oneForEachMuscle(LegacyConfig config) {
        Map<String, String> names = names(config);
        return MUSCLES.keySet().stream().allMatch(pool -> names.entrySet().stream()
                .anyMatch(name -> name.getValue().equals(ofOne(pool, name.getKey()))));
    }

    /** One muscle of the triceps surae has this tract and no other, and the other two have the others. */
    private static boolean eachHasItsOwn(Set<String> own, Set<String> ofOthers) {
        return MUSCLES.keySet().containsAll(own)
                && MUSCLES.keySet().stream().allMatch(pool -> own.contains(pool) != ofOthers.contains(pool));
    }

    private static String ofOne(String pool, String tract) {
        return "Descending command of the " + MUSCLES.get(pool) + " (" + NeuronVO.convertName(tract, false) + ")";
    }

    /** Every name that a scenario can get, for the tests of the translations. */
    static Set<String> everyName() {
        Set<String> names = new TreeSet<>();
        COMMANDS.values().forEach(command -> names.add(command.name()));
        MUSCLES.keySet().forEach(pool -> OF_ONE_MUSCLE.forEach(tract -> names.add(ofOne(pool, tract))));
        return names;
    }

    /** The codes of those two tracts whose name does not say it, for the note beside the name. */
    public static Set<String> noted(LegacyConfig config) {
        Set<String> noted = tracts(config);
        noted.removeAll(names(config).keySet());
        return noted;
    }

    /** A synapse from the tract to the motoneurons of a pool, on or off. */
    private static boolean onMotoneurons(Map<String, Object> synapse, String tract) {
        return String.valueOf(synapse.get("CD_CONDUCTANCE_TYPE")).startsWith("TR " + tract + "-MN ");
    }

    private static boolean on(Map<String, Object> synapse) {
        return active(synapse) && number(synapse.get("GMAX")) != 0 && number(synapse.get("CONNECTIVITY")) > 0;
    }

    private static boolean active(Map<String, Object> row) {
        Object active = row.get("ACTIVE");
        return active instanceof Boolean b ? b : number(active) != 0;
    }

    private static List<Map<String, Object>> rows(LegacyConfig config, String name) {
        LegacyConfig.Table table = config.tables().get(name);
        List<Map<String, Object>> rows = new ArrayList<>();
        if (table != null) {
            for (List<Object> values : table.rows()) {
                Map<String, Object> row = new HashMap<>();
                for (int i = 0; i < table.columns().size() && i < values.size(); i++) {
                    row.put(table.columns().get(i), values.get(i));
                }
                rows.add(row);
            }
        }
        return rows;
    }

    private static double number(Object value) {
        try {
            return value instanceof Number n ? n.doubleValue() : value == null ? 0 : Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
