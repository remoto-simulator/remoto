package br.remoto.web.editor;

import br.remoto.core.scenario.Scenario;
import br.remoto.web.i18n.Messages;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The parameters that the articles print in their table, with the symbols they use, for the muscles that
 * the scenario has (issue #225). Each one is a field of a screen of the editor, found by the property it
 * edits, so its value is the one of the whole list ({@link ScenarioParameters#screens}).
 *
 * <p>A parameter that goes with the size of the motor unit is its range from the smallest unit (type S)
 * to the largest (type FF), as in the articles. One that the engine does not read with the choices of the
 * scenario has an empty value.
 */
final class ParameterSummary {

    private static final List<String> MUSCLES = List.of("SOL", "MG", "LG", "TA");
    private static final List<String> MOTOR_UNITS = List.of("S", "FR", "FF");
    private static final List<String> AFFERENTS = List.of("Ia", "Ib", "II");
    private static final List<String> INTERNEURONS = List.of("IN_ext", "IN_flex");
    private static final String RANGE = " – ";

    private final LegacyEditor editor;
    private final Scenario scenario;
    private final Map<String, ScreenView> views = new LinkedHashMap<>();
    /** The muscles with motoneurons that the engine builds. */
    private final List<String> muscles;

    ParameterSummary(LegacyEditor editor, Scenario scenario) {
        this.editor = editor;
        this.scenario = scenario;
        this.muscles = MUSCLES.stream()
                .filter(m -> editor.presentTypes(m).stream().anyMatch(MOTOR_UNITS::contains)).toList();
    }

    List<ScenarioParameters.Topic> topics() {
        return List.of(
                topic("simulation",
                        line("duration", "T", "ms", one("start", Map.of(), "duration")),
                        line("step", "Δt", "ms", one("start", Map.of(), "step")),
                        line("seed", "", "", Long.toString(scenario.seed())),
                        line("muscles", "", "", String.join(", ", muscles)),
                        line("membraneModel", "", "", perMuscle(m -> one("motoneuron", pool(m), "cdMotoneuronModel"))),
                        line("muscleModel", "", "", perMuscle(m -> one("motorunit", pool(m), "cdMuscleModel"))),
                        line("jointModel", "", "", one("joint", Map.of(), "cdJointModel"))),
                topic("command",
                        line("tractAxons", "N_tract", "", tracts("quantity")),
                        line("tractDistribution", "", "", tracts("distribution")),
                        line("tractInterval", "ISI", "ms", tracts("mean")),
                        line("tractSignal", "", "", tracts("cdSignal")),
                        line("tractTarget", "", "", modulated("modType")),
                        line("tractPeak", "", "", modulated("amp")),
                        line("tractSeries", "", "", tracts("rateSeries")),
                        line("noiseInterval", "ISI_noise", "ms", active("input", Map.of(), 1, "mean"))),
                topic("stimulus",
                        line("stimulus", "I_stim", "mA", active("stimulation", Map.of(), 1, "amp")),
                        line("stimulusRate", "f_stim", "Hz", active("stimulation", Map.of(), 1, "freq")),
                        line("stimulusStart", "", "ms", active("stimulation", Map.of(), 1, "tini")),
                        line("stimulusStop", "", "ms", active("stimulation", Map.of(), 1, "tfin")),
                        line("current", "I_inj", "nA", currents("imax")),
                        line("currentPeak", "", "nA", currents("amp"))),
                topic("motoneurons",
                        line("motoneurons", "N_MN", "", perMuscle(m -> cells(m, MOTOR_UNITS))),
                        line("lostMotoneurons", "", "", perMuscle(m -> one("motoneuron", pool(m), "motoneuronLoss"))),
                        line("capacitance", "C_m", "µF/cm²", perMuscle(m -> units("motoneuron", m, "cm", false))),
                        line("axialResistivity", "R_i", "Ω·cm", perMuscle(m -> units("motoneuron", m, "ri", false))),
                        line("somaResistance", "R_m,soma", "Ω·cm²", perMuscle(m -> units("motoneuron", m, "rmSoma", true))),
                        line("dendriteResistance", "R_m,dend", "Ω·cm²", perMuscle(m -> units("motoneuron", m, "rmDend", true))),
                        line("somaDiameter", "d_soma", "µm", perMuscle(m -> units("motoneuron", m, "dsoma", true))),
                        line("somaLength", "l_soma", "µm", perMuscle(m -> units("motoneuron", m, "lsoma", true))),
                        line("dendriteDiameter", "d_dend", "µm", perMuscle(m -> units("motoneuron", m, "ddend", true))),
                        line("dendriteLength", "l_dend", "µm", perMuscle(m -> units("motoneuron", m, "ldend", true))),
                        line("threshold", "V_th", "mV", perMuscle(m -> units("motoneuron", m, "threshold", true))),
                        line("sodium", "g_Na", "mS/cm²", perMuscle(m -> channel(m, "gNaM", "gmax"))),
                        line("fastPotassium", "g_Kf", "mS/cm²", perMuscle(m -> channel(m, "gKN", "gmax"))),
                        line("slowPotassium", "g_Ks", "mS/cm²", perMuscle(m -> channel(m, "gKQ", "gmax"))),
                        line("calcium", "g_Ca", "mS/cm²", perMuscle(m -> channel(m, "gCaP", "gmax"))),
                        line("sodiumPotential", "E_Na", "mV", perMuscle(m -> channel(m, "gNaM", "e"))),
                        line("fastPotassiumPotential", "E_Kf", "mV", perMuscle(m -> channel(m, "gKN", "e"))),
                        line("slowPotassiumPotential", "E_Ks", "mV", perMuscle(m -> channel(m, "gKQ", "e"))),
                        line("calciumPotential", "E_Ca", "mV", perMuscle(m -> channel(m, "gCaP", "e"))),
                        line("motorVelocity", "v_MN", "m/s", perMuscle(this::motorVelocity)),
                        line("motorThreshold", "I_th,MN", "mA", perMuscle(m -> units("motoneuron", m, "axonThreshold", true)))),
                topic("muscle",
                        line("twitch", "A", "N", perMuscle(m -> firstOf(units("musculotendon", m, "twitchTension", true),
                                raikova(m, "twitchTension1Raikova", "twitchTension2Raikova")))),
                        line("contractionTime", "T_c", "ms", perMuscle(m -> firstOf(
                                units("musculotendon", m, "contractionTime", true),
                                raikova(m, "contractionTime1Raikova", "contractionTime2Raikova")))),
                        line("tetanus", "", "", perMuscle(m -> units("motorunit", m, "twTet", true))),
                        line("maximalForce", "F_0", "N", perMuscle(m -> one("musculotendon", pool(m), "maximumMuscleForce"))),
                        line("optimalLength", "L_0", "m", perMuscle(m -> one("musculotendon", pool(m), "optimalLength")))),
                topic("afferents",
                        line("afferents", "N_aff", "", perMuscle(m -> cells(m, AFFERENTS))),
                        line("afferentVelocity", "v_aff", "m/s", perMuscle(this::afferentVelocity)),
                        line("iaConductance", "g_Ia", "nS", perMuscle(this::iaConductance)),
                        line("interneurons", "N_IN", "", per(INTERNEURONS, pool -> cells(pool, null)))));
    }

    private static ScenarioParameters.Topic topic(String key, ScenarioParameters.Line... lines) {
        return new ScenarioParameters.Topic(key, Messages.msg("parameters.topic." + key), List.of(lines));
    }

    private static ScenarioParameters.Line line(String key, String symbol, String unit, String value) {
        return new ScenarioParameters.Line(key, symbol, Messages.msg("parameters." + key), unit, value);
    }

    // ---- where the values are

    private static Map<String, String> pool(String muscle) {
        return Map.of("pool", muscle);
    }

    private ScreenView view(String screen, Map<String, String> selection) {
        return views.computeIfAbsent(screen + new java.util.TreeMap<>(selection), k -> editor.view(screen, selection));
    }

    /** The rows of one item of a screen, without the titles. */
    private static List<ScreenView.Row> rows(ScreenView.Section section) {
        return section.rows().stream().filter(r -> !r.header()).toList();
    }

    /** The cells of a screen that edit a property, one for each item, those the engine reads. */
    private List<ScreenView.Cell> cellsOf(String screen, Map<String, String> selection, String property) {
        return allCellsOf(screen, selection, property).stream().filter(c -> c.idle() == null).toList();
    }

    private List<ScreenView.Cell> allCellsOf(String screen, Map<String, String> selection, String property) {
        List<ScreenView.Cell> found = new ArrayList<>();
        for (ScreenView.Section section : view(screen, selection).sections()) {
            for (ScreenView.Row row : rows(section)) {
                for (ScreenView.Cell cell : row.cells()) {
                    if (ScenarioParameters.accessor(cell).equals(property)) {
                        found.add(cell);
                    }
                }
            }
        }
        return found;
    }

    /** The value of a property that the screen has once; empty when the engine does not read it. */
    private String one(String screen, Map<String, String> selection, String property) {
        List<ScreenView.Cell> cells = cellsOf(screen, selection, property);
        return cells.isEmpty() ? "" : ScenarioParameters.text(cells.get(0));
    }

    private static String firstOf(String... values) {
        for (String value : values) {
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    /** "SOL: 44 – 53; TA: 40 – 50", the muscles of the same value together, and the value alone if all have it. */
    private String perMuscle(Function<String, String> of) {
        return per(muscles, of);
    }

    private static String per(List<String> places, Function<String, String> of) {
        Map<String, List<String>> byValue = new LinkedHashMap<>();
        for (String place : places) {
            byValue.computeIfAbsent(of.apply(place), v -> new ArrayList<>()).add(place);
        }
        if (byValue.size() == 1) {
            return byValue.keySet().iterator().next();
        }
        List<String> parts = new ArrayList<>();
        byValue.forEach((value, same) -> parts.add(String.join(", ", same) + ": " + (value.isEmpty() ? "—" : value)));
        return String.join("; ", parts);
    }

    // ---- the units of a muscle

    /**
     * A property of the motor units of a muscle, over the types that the scenario has: the range from the
     * smallest unit to the largest or, when the values do not go from one end to the other, those of each
     * type.
     */
    private String units(String screen, String muscle, String property, boolean paired) {
        List<ScreenView.Cell> from = cellsOf(screen, pool(muscle), paired ? property + "1" : property);
        List<ScreenView.Cell> to = paired ? cellsOf(screen, pool(muscle), property + "2") : from;
        return range(muscle, from, to);
    }

    /** The twitch of the model of Raikova and Aladjov, whose properties have the number in the middle. */
    private String raikova(String muscle, String from, String to) {
        return range(muscle, cellsOf("musculotendon", pool(muscle), from), cellsOf("musculotendon", pool(muscle), to));
    }

    private String range(String muscle, List<ScreenView.Cell> from, List<ScreenView.Cell> to) {
        List<String> types = new ArrayList<>();
        List<String> starts = new ArrayList<>();
        List<String> ends = new ArrayList<>();
        Set<String> present = editor.presentTypes(muscle);
        for (int i = 0; i < from.size() && i < MOTOR_UNITS.size(); i++) {
            if (present.contains(MOTOR_UNITS.get(i))) {
                types.add(MOTOR_UNITS.get(i));
                starts.add(ScenarioParameters.text(from.get(i)));
                ends.add(ScenarioParameters.text(to.get(i)));
            }
        }
        return range(types, starts, ends);
    }

    /** From the first start to the last end when the values in between go one way; else type by type. */
    static String range(List<String> types, List<String> starts, List<String> ends) {
        if (types.isEmpty()) {
            return "";
        }
        List<Double> path = new ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            path.add(Double.valueOf(starts.get(i)));
            path.add(Double.valueOf(ends.get(i)));
        }
        boolean up = true;
        boolean down = true;
        for (int i = 1; i < path.size(); i++) {
            up &= path.get(i) >= path.get(i - 1);
            down &= path.get(i) <= path.get(i - 1);
        }
        if (up || down) {
            return span(starts.get(0), ends.get(ends.size() - 1));
        }
        List<String> each = new ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            each.add(span(starts.get(i), ends.get(i)));
        }
        return ScenarioParameters.byName(types, each, ", ");
    }

    private static String span(String from, String to) {
        return from.equals(to) ? from : from + RANGE + to;
    }

    /** A property of a channel of the motoneurons, over the types that the scenario has. */
    private String channel(String muscle, String code, String property) {
        List<String> types = new ArrayList<>();
        List<String> values = new ArrayList<>();
        for (String type : MOTOR_UNITS) {
            if (!editor.presentTypes(muscle).contains(type)) {
                continue;
            }
            ScreenView view = view("conductance", Map.of("pool", muscle, "type", type));
            for (ScreenView.Row row : rows(view.sections().get(0))) {
                for (ScreenView.Cell cell : row.cells()) {
                    if (row.label().startsWith(code + "-") && ScenarioParameters.accessor(cell).equals(property)
                            && cell.idle() == null) {
                        types.add(type);
                        values.add(ScenarioParameters.text(cell));
                    }
                }
            }
        }
        return ScenarioParameters.byName(types, values, ", ");
    }

    /** How many cells of these types (all, if {@code null}) are on in a pool: "S 800, FR 50, FF 50". */
    private String cells(String muscle, List<String> types) {
        List<String[]> keys = editor.networkKeys();
        List<ScreenView.Row> rows = rows(view("network", Map.of()).sections().get(0));
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i)[0].equals(muscle) && (types == null || types.contains(keys.get(i)[2]))
                    && rows.get(i).cells().get(0).checked()) {
                parts.add(keys.get(i)[2] + " " + ScenarioParameters.text(rows.get(i).cells().get(1)));
            }
        }
        return String.join(", ", parts);
    }

    /** The velocities of the table or, when the scenario draws them from a Gaussian, those of the Gaussian. */
    private String motorVelocity(String muscle) {
        String gaussian = one("motoneuron", pool(muscle), "velocityGaussian");
        return gaussian.isEmpty() ? units("motoneuron", muscle, "axonVelocity", true) : gaussian(gaussian);
    }

    private String afferentVelocity(String muscle) {
        // a type with the Gaussian does not read its velocities, and keeps its place in the lists
        List<ScreenView.Cell> from = allCellsOf("sensory", pool(muscle), "axonVelocity1");
        List<ScreenView.Cell> to = allCellsOf("sensory", pool(muscle), "axonVelocity2");
        List<ScreenView.Cell> drawn = allCellsOf("sensory", pool(muscle), "velocityGaussian");
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < from.size() && i < AFFERENTS.size(); i++) {
            if (editor.presentTypes(muscle).contains(AFFERENTS.get(i))) {
                String gaussian = i < drawn.size() ? ScenarioParameters.text(drawn.get(i)) : "";
                parts.add(AFFERENTS.get(i) + " " + (gaussian.isEmpty()
                        ? span(ScenarioParameters.text(from.get(i)), ScenarioParameters.text(to.get(i)))
                        : gaussian(gaussian)));
            }
        }
        return String.join(", ", parts);
    }

    /** "44 – 53 (48.5 ± 3.3)" for the mean, the standard deviation, the minimum and the maximum. */
    static String gaussian(String text) {
        String[] n = text.trim().split("\\s+");
        return n.length == 4 ? span(n[2], n[3]) + " (" + n[0] + " ± " + n[1] + ")" : text;
    }

    /** The conductance of the synapses that are on from the Ia fibers to the motoneurons of a muscle. */
    private String iaConductance(String muscle) {
        ScreenView view = view("synapse", Map.of("pool", muscle, "typePre", "active", "typePos", "active"));
        List<Double> values = new ArrayList<>();
        for (ScreenView.Row row : rows(view.sections().get(0))) {
            if (row.label().startsWith("AF Ia ") && row.label().contains("→ MN") && row.cells().get(0).checked()) {
                row.cells().stream().filter(c -> ScenarioParameters.accessor(c).equals("gmax"))
                        .forEach(c -> values.add(Double.valueOf(c.value())));
            }
        }
        values.sort(null);
        return values.isEmpty() ? "" : span(ScenarioParameters.number(values.get(0).toString()),
                ScenarioParameters.number(values.get(values.size() - 1).toString()));
    }

    // ---- what is on

    /** A property of the items of a block that are on: "PTN: 12", by the name of the item before its colon. */
    private String active(String screen, Map<String, String> selection, int part, String property) {
        List<String> parts = new ArrayList<>();
        for (ScreenView.Row row : rows(view(screen, selection).sections().get(part))) {
            if (row.cells().get(0).checked()) {
                row.cells().stream().filter(c -> ScenarioParameters.accessor(c).equals(property))
                        .forEach(c -> parts.add(row.label().replaceFirst(": .*", "") + ": " + ScenarioParameters.text(c)));
            }
        }
        return String.join("; ", parts);
    }

    /**
     * A property of the descending tracts that are on, by their code ("CM_ext: 400"). A zero is left out:
     * a tract modulated in rate has no mean interval, and one modulated by a series has no peak.
     */
    private String tracts(String property) {
        return tracts(property, false);
    }

    /** As {@link #tracts(String)}, only of the tracts with a modulating signal. */
    private String modulated(String property) {
        return tracts(property, true);
    }

    private String tracts(String property, boolean modulated) {
        List<ScreenView.Section> sections = view("input", Map.of()).sections();
        List<ScreenView.Row> tracts = rows(sections.get(0));
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < tracts.size(); i++) {
            ScreenView.Row tract = tracts.get(i);
            boolean signal = tract.cells().stream().anyMatch(c -> ScenarioParameters.accessor(c).equals("cdSignal")
                    && !c.selected().equals("none") && !c.selected().equals(Field.KEEP));
            if (!tract.cells().get(0).checked() || modulated && !signal) {
                continue;
            }
            String item = "p\\d+\\.i" + i + "\\." + property;
            for (ScreenView.Section section : sections) {
                rows(section).stream().flatMap(r -> r.cells().stream()).filter(c -> c.name().matches(item))
                        .filter(c -> section == sections.get(0) || !property.equals("mean"))
                        .map(ScenarioParameters::text).filter(v -> !v.isEmpty() && !v.equals("0"))
                        .forEach(v -> parts.add(code(tract.label()) + ": " + v));
            }
        }
        return String.join("; ", parts);
    }

    /** "CM_ext" for "Direct corticomotor (CM_ext)". */
    private static String code(String label) {
        return label.replaceFirst(".*\\(([^()]+)\\)$", "$1");
    }

    /** A property of the currents that are on, by the pool and the type of cell that receives them. */
    private String currents(String property) {
        List<String> parts = new ArrayList<>();
        for (Field.Option pool : view("injectedCurrent", Map.of()).selectors().get(0).options()) {
            for (ScreenView.Row row : rows(view("injectedCurrent", Map.of("pool", pool.value())).sections().get(0))) {
                if (row.cells().get(0).checked()) {
                    row.cells().stream().filter(c -> ScenarioParameters.accessor(c).equals(property))
                            .forEach(c -> parts.add(pool.value() + " " + row.label() + ": " + ScenarioParameters.text(c)));
                }
            }
        }
        return String.join("; ", parts);
    }
}
