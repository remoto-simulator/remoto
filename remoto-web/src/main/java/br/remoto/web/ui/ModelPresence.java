package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What of the structure of the model a scenario leaves out, for the figure of the editor to fade it
 * (request of 03/12/2026: the figure, all lit, suggested every element was in every scenario).
 *
 * <p>Only presence, by the rules the engine itself follows when it builds the model:
 * <ul>
 *   <li>a group of neurons exists when its row in NEURON_TYPE is ACTIVE with QUANTITY above zero
 *       (NetworkFactory and NeuralTractFactory skip the others);</li>
 *   <li>the nerve is stimulated when a row of NERVE is ACTIVE, with a PEAK other than zero and a
 *       START inside the duration of the scenario (the pulse train goes from START to STOP);</li>
 *   <li>a current is injected when a row of INJECTED_CURRENT is ACTIVE, with IMAX other than zero
 *       or a signal with an amplitude, on a group of neurons that exists (StimulationFactory
 *       injects only into the neurons it built).</li>
 * </ul>
 * The muscle, the joint, the nerve and the EMG are always there.
 *
 * <p>{@link #unconnected} says which arrows have their fiber but no synapse to anything present, by
 * the pairs SynapsesFactory goes through: a row of CONDUCTANCE_TYPE ACTIVE, with a GMAX other than
 * zero and a CONNECTIVITY above zero (at least 1% for the descending tracts, as the factory asks),
 * between two groups that exist.
 */
public final class ModelPresence {

    /** The names the figure uses, one per element that can be absent. */
    public static final String SOL = "SOL", MG = "MG", LG = "LG", TA = "TA", MOTONEURONS = "MN",
            RENSHAW = "RC", IA_IN = "IaIn", IB_IN = "IbIn", GII_IN = "gII", INTERNEURONS = "IN",
            IA = "Ia", II = "II", IB = "Ib", SPINDLE = "spindle", GOLGI = "golgi",
            DESCENDING = "DT", NERVE_STIMULATION = "stim", INJECTED_CURRENT = "injected";

    private static final List<String> NUCLEI = List.of(SOL, MG, LG, TA);
    private static final List<String> INTERNEURON_TYPES = List.of(RENSHAW, IA_IN, IB_IN, GII_IN);
    private static final List<String> AFFERENT_TYPES = List.of(IA, II, IB);

    private ModelPresence() {
    }

    /**
     * The elements the scenario leaves out. Nothing, for a scenario that is not of the legacy
     * engine or has no tables: the figure stays as it was, all lit.
     */
    public static Set<String> absent(Scenario scenario) {
        if (!Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault()) || scenario.legacy() == null) {
            return Set.of();
        }
        return absent(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs());
    }

    static Set<String> absent(LegacyConfig config, double durationMs) {
        List<Map<String, Object>> neurons = rows(config, "NEURON_TYPE").stream()
                .filter(r -> flag(r.get("ACTIVE")) && number(r.get("QUANTITY")) > 0).toList();
        Set<String> present = new HashSet<>();
        Set<String> groups = new HashSet<>();
        for (Map<String, Object> r : neurons) {
            String category = text(r.get("CD_CATEGORY"));
            String nucleus = text(r.get("CD_NUCLEUS"));
            String type = text(r.get("CD_NEURON_TYPE"));
            groups.add(nucleus + " " + type);
            switch (category) {
                case "MN" -> { present.add(nucleus); present.add(MOTONEURONS); }
                case "IN" -> { present.add(type); present.add(INTERNEURONS); }
                case "AF" -> present.add(type);
                case "TR" -> present.add(DESCENDING);
                default -> { }
            }
        }
        if (present.contains(IA) || present.contains(II)) {
            present.add(SPINDLE);
        }
        if (present.contains(IB)) {
            present.add(GOLGI);
        }
        boolean stimulated = rows(config, "NERVE").stream().anyMatch(r -> flag(r.get("ACTIVE"))
                && number(r.get("PEAK")) != 0 && number(r.get("START")) < durationMs);
        if (stimulated) {
            present.add(NERVE_STIMULATION);
        }
        boolean injected = rows(config, "INJECTED_CURRENT").stream().anyMatch(r -> flag(r.get("ACTIVE"))
                && (number(r.get("IMAX")) != 0 || hasSignal(r) && number(r.get("AMP")) != 0)
                && groups.contains(text(r.get("CD_NUCLEUS")) + " " + text(r.get("CD_NEURON_TYPE"))));
        if (injected) {
            present.add(INJECTED_CURRENT);
        }

        Set<String> absent = new TreeSet<>();
        List<String> all = new ArrayList<>(NUCLEI);
        all.addAll(INTERNEURON_TYPES);
        all.addAll(AFFERENT_TYPES);
        all.addAll(List.of(MOTONEURONS, INTERNEURONS, SPINDLE, GOLGI, DESCENDING, NERVE_STIMULATION,
                INJECTED_CURRENT));
        for (String e : all) {
            if (!present.contains(e)) {
                absent.add(e);
            }
        }
        return Set.copyOf(absent);
    }

    /** The arrows of the figure that can be present but unconnected. */
    public static final String DT_TO_MN = "DT-MN", DT_TO_IN = "DT-IN";

    /**
     * The arrows whose fiber exists but makes no synapse onto anything present: {@code Ia},
     * {@code II}, {@code Ib}, {@link #DT_TO_MN} and {@link #DT_TO_IN}. Nothing, for a scenario that is
     * not of the legacy engine or has no tables.
     */
    public static Set<String> unconnected(Scenario scenario) {
        if (!Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault()) || scenario.legacy() == null) {
            return Set.of();
        }
        return unconnected(LegacyJson.toConfig(scenario.legacy()));
    }

    /** The targets SynapsesFactory gives each kind of fiber: "MN" is any motoneuron. */
    private static final Map<String, List<String>> TARGETS = Map.of(
            "AF Ia", List.of("MN", "IN IaIn", "IN gII"),
            "AF Ib", List.of("MN", "IN IbIn"),
            "AF II", List.of("MN", "IN IaIn", "IN gII"));

    static Set<String> unconnected(LegacyConfig config) {
        Set<String> groups = new HashSet<>();   // "SOL AF Ia", "IN_ext IN IaIn", "DT TR CM_ext"
        Set<String> kinds = new HashSet<>();    // "AF Ia", "TR"
        for (Map<String, Object> r : rows(config, "NEURON_TYPE")) {
            if (flag(r.get("ACTIVE")) && number(r.get("QUANTITY")) > 0) {
                String category = text(r.get("CD_CATEGORY"));
                String type = text(r.get("CD_NEURON_TYPE"));
                groups.add(text(r.get("CD_NUCLEUS")) + " " + category + " " + type);
                kinds.add("TR".equals(category) ? "TR" : category + " " + type);
            }
        }
        Set<String> connected = new HashSet<>();
        for (Map<String, Object> r : rows(config, "CONDUCTANCE_TYPE")) {
            String code = text(r.get("CD_CONDUCTANCE_TYPE"));   // "AF Ia-MN S", "TR CM_ext-IN IaIn"
            int dash = code.indexOf('-');
            if (dash < 0 || !flag(r.get("ACTIVE")) || number(r.get("GMAX")) == 0) {
                continue;
            }
            String pre = code.substring(0, dash);
            String post = code.substring(dash + 1);
            boolean tract = pre.startsWith("TR ");
            double connectivity = number(r.get("CONNECTIVITY"));
            if (connectivity <= 0 || tract && connectivity < 1) {
                continue;
            }
            if (!groups.contains(text(r.get("CD_NUCLEUS_PRE")) + " " + pre)
                    || !groups.contains(text(r.get("CD_NUCLEUS")) + " " + post)) {
                continue;
            }
            if (tract) {
                connected.add(post.startsWith("MN ") ? DT_TO_MN : post.startsWith("IN ") ? DT_TO_IN : "");
            } else if (TARGETS.containsKey(pre)
                    && TARGETS.get(pre).stream().anyMatch(t -> post.equals(t) || t.equals("MN") && post.startsWith("MN "))) {
                connected.add(pre.substring(3));
            }
        }
        Set<String> unconnected = new TreeSet<>();
        for (String fiber : List.of(IA, II, IB)) {
            if (kinds.contains("AF " + fiber) && !connected.contains(fiber)) {
                unconnected.add(fiber);
            }
        }
        if (kinds.contains("TR")) {
            for (String arrow : List.of(DT_TO_MN, DT_TO_IN)) {
                if (!connected.contains(arrow)) {
                    unconnected.add(arrow);
                }
            }
        }
        return Set.copyOf(unconnected);
    }

    private static boolean hasSignal(Map<String, Object> r) {
        String signal = text(r.get("CD_SIGNAL"));
        return !signal.isEmpty() && !"none".equalsIgnoreCase(signal);
    }

    private static List<Map<String, Object>> rows(LegacyConfig config, String name) {
        LegacyConfig.Table t = config.tables().get(name);
        if (t == null) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (List<Object> row : t.rows()) {
            Map<String, Object> r = new HashMap<>();
            for (int i = 0; i < t.columns().size() && i < row.size(); i++) {
                r.put(t.columns().get(i), row.get(i));
            }
            out.add(r);
        }
        return out;
    }

    private static boolean flag(Object v) {
        return v instanceof Boolean b ? b : number(v) != 0;
    }

    private static double number(Object v) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        if (v instanceof String s && !s.isBlank()) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    private static String text(Object v) {
        return v == null ? "" : v.toString();
    }
}
