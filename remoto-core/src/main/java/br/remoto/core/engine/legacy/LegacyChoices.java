package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.model.receptor.MileusnicSpindle;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.stimulus.NerveStimulation;
import br.remoto.core.model.tract.TractSpikeGenerator;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.text.Texts;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The settings and the columns of the tables whose value is one of a few names, such as the model
 * of the muscle or the shape of a signal, and the check of those names (issue #183).
 *
 * <p>An unknown name used to pass the validation. Then the run used another model without a word
 * ({@code "Hill"} for {@code "hill"} ran the second-order twitch), or dropped the signal, or stopped
 * with an error that did not say which setting was wrong. Now the scenario validator refuses it in
 * both places, and {@link LegacySettings#apply} refuses it in the settings, so that no path into the
 * engine skips the check.
 *
 * <p>A missing or null value stays accepted: the default holds. An empty cell of a table counts as
 * missing. In the tables the engine keeps the reading of the original, in which an unknown code means no modulation, no synaptic dynamics or a
 * tract that does not fire; only the validator refuses it.
 */
final class LegacyChoices {

    private static final List<String> SHAPES = Arrays.stream(Modulation.Shape.values())
            .map(Modulation.Shape::code).filter(Objects::nonNull).toList();

    /** Path in the settings → accepted names; {@code *} is any nerve, muscle or pool. */
    static final Map<String, List<String>> SETTINGS = settings();

    /** "TABLE.COLUMN" → accepted names. */
    static final Map<String, List<String>> COLUMNS = Map.of(
            "DESCENDING_COMMANDS.CD_SIGNAL", SHAPES,
            "DESCENDING_COMMANDS.MOD_TYPE", List.of("ISI", "rate"),
            "INJECTED_CURRENT.CD_SIGNAL", SHAPES,
            "NERVE.CD_SIGNAL", SHAPES,
            "NEURON_TYPE.DISTRIBUTION", Arrays.stream(TractSpikeGenerator.Distribution.values())
                    .map(TractSpikeGenerator.Distribution::code).filter(Objects::nonNull).toList(),
            "SYNAPTIC_DYNAMICS.DYNAMIC_TYPE", List.of(ReMoto.noDynamics, ReMoto.depressing, ReMoto.facilitating));

    private LegacyChoices() {
    }

    private static Map<String, List<String>> settings() {
        Map<String, List<String>> choices = new LinkedHashMap<>();
        choices.put("cdJointModel", ReMoto.JOINT_MODELS);
        choices.put("cdMuscleModel", ReMoto.MUSCLE_MODELS);
        choices.put("cdSpindleModel", ReMoto.SPINDLE_MODELS);
        choices.put("cdGtoModel", ReMoto.GTO_MODELS);
        // nothing reads it, but the editor saves it: checked, so that no file is refused for having it
        choices.put("cdEMGModel", ReMoto.EMG_MODELS);
        choices.put("cdMotoneuronModel", ReMoto.MOTONEURON_MODELS);
        choices.put("recruitmentOrderFES", List.of("linear"));
        choices.put("spindleMass", Arrays.stream(MileusnicSpindle.Mass.values()).map(MileusnicSpindle.Mass::code).toList());
        choices.put("spindleChain", Arrays.stream(MileusnicSpindle.Chain.values()).map(MileusnicSpindle.Chain::code).toList());
        choices.put("persistentCalcium", Arrays.stream(PersistentCalcium.values()).map(PersistentCalcium::code).toList());
        for (String signal : LegacySettings.SIGNALS) {
            choices.put(signal + ".shape", SHAPES);
        }
        choices.put(LegacySettings.NERVE_STIMULUS + ".*.thresholdModel",
                List.of(NerveVO.CURRENT_THRESHOLD, NerveVO.CHARGE_THRESHOLD, NerveVO.NODE_THRESHOLD));
        choices.put(LegacySettings.NERVE_STIMULUS + ".*.pulseSteps",
                Arrays.stream(NerveStimulation.PulseSteps.values()).map(NerveStimulation.PulseSteps::code).toList());
        choices.put(LegacySettings.MUAP_MODEL + ".*", List.of(MotorUnitVO.MUAP_REMOTO, MotorUnitVO.MUAP_FORTRAN));
        choices.put(LegacySettings.HILL_ACTIVATION + ".*", List.of(MotorUnitVO.HILL_SOCDS, MotorUnitVO.HILL_RAIKOVA));
        choices.put(LegacySettings.HILL_ACCELERATION + ".*",
                List.of(MotorUnitVO.HILL_ACCELERATION_REMOTO, MotorUnitVO.HILL_ACCELERATION_FORTRAN));
        choices.put(LegacySettings.REINNERVATION_RULE + ".*",
                List.of(NeuronVO.REINNERVATION_UNIFORM, NeuronVO.REINNERVATION_NEIGHBORS));
        choices.put(LegacySettings.FASCICULATION_ORIGIN + ".*",
                List.of(NeuronVO.FASCICULATION_DISTAL, NeuronVO.FASCICULATION_PROXIMAL));
        return Collections.unmodifiableMap(choices);
    }

    /** One message per setting whose value is not an accepted name; empty when all are. */
    static List<String> problems(Map<?, ?> settings) {
        List<String> problems = new ArrayList<>();
        SETTINGS.forEach((path, accepted) ->
                walk(settings, path.split("\\."), 0, "legacy.settings", accepted, problems));
        return problems;
    }

    private static void walk(Object node, String[] path, int level, String at, List<String> accepted,
                             List<String> problems) {
        if (level == path.length) {
            check(node, at, accepted, problems);
        } else if (node instanceof Map<?, ?> map) {
            if ("*".equals(path[level])) {
                map.forEach((k, v) -> walk(v, path, level + 1, at + "." + k, accepted, problems));
            } else {
                walk(map.get(path[level]), path, level + 1, at + "." + path[level], accepted, problems);
            }
        }
    }

    /**
     * Adds a message for each different unknown name of one column, with the first row that has it: a
     * script that writes a wrong name writes it in every row, and one message says it.
     */
    static void columnProblems(String table, String column, int index, List<?> rows, List<String> problems) {
        List<String> accepted = COLUMNS.get(table + "." + column);
        if (accepted == null) {
            return;
        }
        List<Object> seen = new ArrayList<>();
        for (int r = 0; r < rows.size(); r++) {
            Object value = rows.get(r) instanceof List<?> row && index < row.size() ? row.get(index) : null;
            if (value != null && !String.valueOf(value).isBlank() && !seen.contains(value)) {
                seen.add(value);
                check(value, "legacy.tables." + table + ".rows[" + r + "]." + column, accepted, problems);
            }
        }
    }

    private static void check(Object value, String at, List<String> accepted, List<String> problems) {
        if (value == null || accepted.contains(String.valueOf(value))) {
            return;
        }
        problems.add(Texts.text("legacy.value.unknown", "{0}: unknown value \"{1}\" (accepted: {2})", at,
                String.valueOf(value), String.join(", ", accepted)) + LegacyJson.suggestion(String.valueOf(value), accepted));
    }
}
