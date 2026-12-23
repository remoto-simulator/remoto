package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.neuron.Miscellaneous;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.beans.Introspector;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A wrong name of a model is refused, in the validation and in the engine (issue #183).
 *
 * <p>Before this check, {@code validate} answered "ok" to an unknown name in each of the 19 settings
 * and six columns below. In {@code aidp-force-task-s0} (60 ms, 2026-12-23, commit 93c7a21b), nine of
 * the settings and the six columns also ran to the end without a message: {@code cdMuscleModel}
 * {@code "Hill"} ran the second-order twitch, {@code cdMotoneuronModel} ran the pulse membrane, and a
 * wrong shape left the signal out. The other ten settings stopped the run, two of them with a
 * {@code NullPointerException} that did not name the setting.
 */
class LegacyChoicesTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "aidp-force-task-s0.json");

    static Stream<String> settings() {
        return LegacyChoices.SETTINGS.keySet().stream();
    }

    static Stream<String> columns() {
        return LegacyChoices.COLUMNS.keySet().stream();
    }

    @ParameterizedTest
    @MethodSource("settings")
    void anUnknownNameInASettingIsRefusedByTheValidationAndByTheEngine(String path) throws Exception {
        String concrete = concrete(path);
        Map<String, Object> settings = settings(concrete, "banana");
        List<String> accepted = LegacyChoices.SETTINGS.get(path);

        assertThat(ScenarioValidator.validate(with(settings)))
                .as("the setting, the value and the accepted names, in one message")
                .containsExactly("legacy.settings." + concrete + ": valor desconhecido \"banana\" (aceitos: "
                        + String.join(", ", accepted) + ")");
        assertThatThrownBy(() -> LegacySettings.apply(new Configuration(), settings))
                .as("a path into the engine that skips the validation still meets the check")
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(concrete)
                .hasMessageContaining("banana");
    }

    /** The case of issue #183: one wrong letter, and the message says which name was meant. */
    @ParameterizedTest
    @MethodSource("settings")
    void aNameThatDiffersOnlyInTheCaseIsRefusedWithTheRightOne(String path) throws Exception {
        for (String name : LegacyChoices.SETTINGS.get(path)) {
            String wrong = name.equals(name.toUpperCase()) ? name.toLowerCase() : name.toUpperCase();
            assertThat(ScenarioValidator.validate(with(settings(concrete(path), wrong))))
                    .as(path + " = " + wrong).singleElement().asString().endsWith("(quis dizer " + name + "?)");
        }
    }

    @ParameterizedTest
    @MethodSource("settings")
    void everyAcceptedNamePasses(String path) throws Exception {
        for (String name : LegacyChoices.SETTINGS.get(path)) {
            assertThat(LegacyChoices.problems(settings(concrete(path), name))).as(path + " = " + name).isEmpty();
        }
        Map<String, Object> missing = settings(concrete(path), null);
        assertThat(LegacyChoices.problems(missing)).as("without a value, the default holds").isEmpty();
    }

    /** One message per wrong name, not one per row: a script writes the same mistake in every row. */
    @ParameterizedTest
    @MethodSource("columns")
    void anUnknownNameInAColumnOfTheTablesIsRefusedOnce(String key) throws Exception {
        String[] names = key.split("\\.");
        Scenario scenario = scenario();
        Map<String, Object> table = map(map(scenario.legacy().get("tables")).get(names[0]));
        int column = ((List<?>) table.get("columns")).indexOf(names[1]);
        assertThat(column).as(key + " is a column of the scenario").isNotNegative();
        for (Object row : (List<?>) table.get("rows")) {
            set(row, column, "banana");
        }
        assertThat(ScenarioValidator.validate(scenario)).containsExactly("legacy.tables." + names[0] + ".rows[0]."
                + names[1] + ": valor desconhecido \"banana\" (aceitos: "
                + String.join(", ", LegacyChoices.COLUMNS.get(key)) + ")");

        for (Object row : (List<?>) table.get("rows")) {
            set(row, column, null);
        }
        assertThat(LegacyJson.problems(scenario.legacy())).as("the tables of the old site have nulls here").isEmpty();
    }

    /** A new setting that holds a name has to enter the list: without it, a typo of its value passes. */
    @Test
    void everyTextPropertyOfTheSettingsHasItsNames() throws Exception {
        List<String> texts = Arrays.stream(Introspector.getBeanInfo(Configuration.class).getPropertyDescriptors())
                .filter(p -> p.getPropertyType() == String.class && LegacySettings.PROPERTIES.contains(p.getName()))
                .map(p -> p.getName()).toList();
        assertThat(texts).isNotEmpty().allSatisfy(t -> assertThat(LegacyChoices.SETTINGS).containsKey(t));
    }

    /** Where the model is built, an unknown name no longer falls into the last branch. */
    @ParameterizedTest
    @CsvSource({"cdMuscleModel, Hill", "cdJointModel, Isometric", "cdSpindleModel, mileusnic", "cdGtoModel, Crago"})
    void theEngineRefusesAModelItDoesNotHave(String setting, String wrong) throws Exception {
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario().legacy()));
        switch (setting) {
            case "cdMuscleModel" -> conf.setCdMuscleModel(wrong);
            case "cdJointModel" -> conf.setCdJointModel(wrong);
            case "cdSpindleModel" -> conf.setCdSpindleModel(wrong);
            default -> conf.setCdGtoModel(wrong);
        }
        assertThatThrownBy(() -> new LegacyEngine(1).run(conf, 1, 1, 0.05, new Recorder()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(setting).hasMessageContaining(wrong);
    }

    @Test
    void theMotoneuronRefusesAMembraneItDoesNotHave() {
        Miscellaneous misc = new Miscellaneous();
        misc.setMotoneuronModel("mnModelcontinuous");
        assertThatThrownBy(() -> new Motoneuron(new NeuronVO(), 0, 0, misc))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cdMotoneuronModel").hasMessageContaining(ReMoto.mnModelContinuous);
    }

    private static String concrete(String path) {
        return path.replace("nerveStimulus.*", "nerveStimulus.PTN").replace("*", "SOL");
    }

    /** The nested maps of a path such as {@code nerveStimulus.PTN.pulseSteps}. */
    private static Map<String, Object> settings(String path, Object value) {
        Map<String, Object> top = new LinkedHashMap<>();
        Map<String, Object> at = top;
        String[] keys = path.split("\\.");
        for (int i = 0; i < keys.length - 1; i++) {
            Map<String, Object> next = new LinkedHashMap<>();
            at.put(keys[i], next);
            at = next;
        }
        at.put(keys[keys.length - 1], value);
        return top;
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
    }

    private static Scenario with(Map<String, Object> settings) throws Exception {
        Scenario base = scenario();
        Map<String, Object> legacy = new LinkedHashMap<>(base.legacy());
        legacy.put("settings", settings);
        return new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(), base.stepMs(),
                base.engine(), legacy);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static void set(Object row, int column, Object value) {
        ((List<Object>) row).set(column, value);
    }
}
