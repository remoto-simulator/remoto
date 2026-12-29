package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacySettings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The tracts {@code CM_ext} and {@code CM_flex} whose axons stand for the whole descending command (issue #239): the original
 * calls them "Direct corticomotor", and the calibrated profile of the ankle gives them, from version 3, more axons than the
 * direct connections from the cortex can explain (issue #230; sections 26.4 and 37.10 of the model notes). The name stays,
 * and the screens put a note beside it.
 *
 * <p>A saved scenario has the values of a profile and not its name, so the two marks are read from the values:
 * <ol>
 *   <li>the weight of the tracts by the size of the motoneuron ({@code tractSizeWeight}), which is of the calibrated
 *       scenarios: the legacy ones do not have it, and keep the name of the original alone, even those where each motoneuron
 *       receives 400 axons;</li>
 *   <li>more than {@link #MOST_DIRECT_AXONS} axons on each motoneuron of that pool. Version 3 gives 360, and versions 1 and 2
 *       gave 120 and 80.</li>
 * </ol>
 * Nothing is compared with the 1200 and 1800 axons of the profile: who changes them keeps the note while it is true, and who
 * writes 1200 axons in a legacy scenario does not get it.
 */
public final class WholeCommand {

    /** The most axons with a direct connection from the cortex that the sources give to a motoneuron (section 26.4). */
    static final int MOST_DIRECT_AXONS = 140;

    private static final List<String> TRACTS = List.of("CM_ext", "CM_flex");

    private WholeCommand() {
    }

    /** The codes of those tracts in a scenario, on or off; empty in a legacy one. */
    public static Set<String> tracts(LegacyConfig config) {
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
            for (String tract : TRACTS) {
                if (String.valueOf(synapse.get("CD_CONDUCTANCE_TYPE")).startsWith("TR " + tract + "-MN ")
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
