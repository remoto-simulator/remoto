package br.remoto.core.scenario;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ScenarioValidatorTest {

    private static final Map<String, Object> CONFIG = Map.of("format", "remoto-legacy-db/1");

    @Test
    void aValidScenarioHasNoErrors() {
        Scenario s = new Scenario(null, "ok", "", 1, 1, 100, 0.05, Scenario.ENGINE_LEGACY, CONFIG);

        assertThat(ScenarioValidator.validate(s)).isEmpty();
    }

    @Test
    void pointsAtEveryInvalidField() {
        Scenario s = new Scenario(null, " ", "", 99, 1, -1, 0, null, null);

        assertThat(ScenarioValidator.validate(s)).containsExactlyInAnyOrder(
                "name: required",
                "schemaVersion: expected 1 (the file is of another version of the scenario format)",
                "durationMs: must be greater than zero",
                "stepMs: must be greater than zero",
                "legacy: required (the configuration of the model)");
    }

    @Test
    void limitsTheNumberOfSteps() {
        Scenario s = new Scenario(null, "longo", "", 1, 1, 1_000_000, 0.01, Scenario.ENGINE_LEGACY, CONFIG);

        assertThat(ScenarioValidator.validate(s)).anyMatch(e -> e.startsWith("durationMs/stepMs"));
    }

    /**
     * {@code Simulation.run} does {@code totSteps = (int)(tFin/step)}, which truncates. While
     * {@code totalSteps()} rounded, the two disagreed by one whenever the duration is not an exact
     * multiple of the step, and the validator counted a step the engine never runs.
     */
    @Test
    void theStepCountIsTheEngines() {
        assertThat(steps(8.6, 0.05)).as("8.6 / 0.05 = 171.999…: truncates to 171").isEqualTo(171);
        assertThat(steps(4.3, 0.05)).as("4.3 / 0.05 = 85.999…").isEqualTo(85);
        assertThat(steps(9.1, 0.05)).as("9.1 / 0.05 = 181.999…").isEqualTo(181);
        assertThat(steps(16.2, 0.05)).as("16.2 / 0.05 = 323.999…").isEqualTo(323);
        assertThat(steps(100, 0.05)).as("an exact multiple stays exact").isEqualTo(2000);
        assertThat(steps(5000, 0.05)).as("the duration of the default scenario").isEqualTo(100_000);
    }

    /**
     * Before this check, a scenario that asked for an engine that does not exist passed the whole
     * validation and failed only when run, in {@code Engines.forScenario}. The error came late and
     * without telling a misspelled identifier from an engine not registered yet, which are
     * different problems for whoever edits the scenario. The set of valid identifiers is known at
     * validation time, in {@link Scenario#KNOWN_ENGINES}.
     */
    @Test
    void anUnknownEngineIsRefusedByTheValidation() {
        Scenario s = new Scenario(null, "ok", "", 1, 1, 100, 0.05, "remoto2", CONFIG);

        assertThat(ScenarioValidator.validate(s))
                .containsExactly("engine: unknown engine \"remoto2\" (available: legacy)");
    }

    /**
     * The field is optional: missing or blank, {@link Scenario#engineOrDefault()} returns
     * {@value Scenario#ENGINE_LEGACY}. Validating the identifier must not turn that omission into
     * an error: a scenario written by hand or by a script may leave it out and depends on the default.
     * The public scenarios do not: all of them name their engine (counted on 2026-12-22).
     */
    @Test
    void aMissingOrBlankEngineFallsBackToTheDefaultWithoutError() {
        assertThat(ScenarioValidator.validate(
                new Scenario(null, "ok", "", 1, 1, 100, 0.05, null, CONFIG)))
                .as("missing").isEmpty();
        assertThat(ScenarioValidator.validate(
                new Scenario(null, "ok", "", 1, 1, 100, 0.05, "  ", CONFIG)))
                .as("blank").isEmpty();
    }

    /**
     * An unknown engine does not skip the rest of the validation: the errors add up, so that
     * whoever fixes the identifier does not discover the other problems one at a time.
     */
    @Test
    void anUnknownEngineDoesNotHideTheOtherErrors() {
        Scenario s = new Scenario(null, " ", "", 1, 1, -1, 0.05, "nenhum", CONFIG);

        assertThat(ScenarioValidator.validate(s)).containsExactlyInAnyOrder(
                "name: required",
                "durationMs: must be greater than zero",
                "engine: unknown engine \"nenhum\" (available: legacy)");
    }

    /**
     * The three kinds of typo that used to pass the validation and run with the defaults, each in a
     * public scenario: a table the reader does not know is skipped, so the neurons of the scenario
     * would be the empty list; a column the reader does not know; a key of the settings
     * {@code LegacySettings} does not read. All three are reported at once, each with its path.
     */
    @Test
    void misspelledTableColumnAndSettingAreReportedWithTheirPaths() throws Exception {
        Map<String, Object> legacy = publicLegacy("legacy-soleus-contraction");
        Map<String, Object> tables = map(legacy.get("tables"));
        tables.put("NEURON_TYP", tables.remove("NEURON_TYPE"));
        List<Object> columns = list(map(tables.get("CONDUCTANCE_TYPE")).get("columns"));
        assertThat(columns.get(4)).isEqualTo("GMAX");
        columns.set(4, "GMAXX");
        legacy.put("settings", new LinkedHashMap<>(Map.of("cdJointModle", "imposed")));

        assertThat(ScenarioValidator.validate(legacyScenario(legacy))).containsExactlyInAnyOrder(
                "legacy.tables.NEURON_TYP: unknown table (did you mean NEURON_TYPE?)",
                "legacy.tables.CONDUCTANCE_TYPE.columns[4]: unknown column \"GMAXX\" (did you mean GMAX?)",
                "legacy.settings.cdJointModle: unknown key (did you mean cdJointModel?)");
    }

    /**
     * The table reader refuses an unknown table or column only when the table has rows, as the
     * INSERT of the original database did, so an empty one passed even the load. The validator
     * refuses it with or without rows.
     */
    @Test
    void anEmptyTableWithAnUnknownNameOrColumnIsRefusedToo() {
        assertThat(ScenarioValidator.validate(legacyScenario(tables(Map.of(
                "neuron_type", table(List.of("CD_NEURON_TYPE")),
                "MARKOV_TYPE", table(List.of("CD_MARKOV_TYPE", "ID_CONFIGURATION", "TPEAKS")),
                "SOMETHING_ELSE", table(List.of("X")))))))
                .containsExactlyInAnyOrder(
                        "legacy.tables.neuron_type: unknown table (did you mean NEURON_TYPE?)",
                        "legacy.tables.MARKOV_TYPE.columns[2]: unknown column \"TPEAKS\" (did you mean TPEAK?)",
                        "legacy.tables.SOMETHING_ELSE: unknown table");
    }

    /** NOTHING and SCENARIO_MODELS are in every public scenario, and nothing reads them. */
    @Test
    void theTablesTheEngineAcceptsWithoutReadingStayValid() {
        assertThat(ScenarioValidator.validate(legacyScenario(tables(Map.of(
                "NOTHING", table(List.of("ID_CONFIGURATION", "CD_MUSCLE", "OPTIMAL_LENGTH")),
                "SCENARIO_MODELS", table(List.of("ID_CONFIGURATION", "JOINT_MODEL", "GTO_MODEL")))))))
                .isEmpty();
    }

    /** Inside a signal and inside the stimulus of a nerve, the fields are names too. */
    @Test
    void misspelledFieldsInsideTheSettingsAreReported() {
        Map<String, Object> legacy = new LinkedHashMap<>(CONFIG);
        legacy.put("settings", Map.of(
                "jointAngleSignal", Map.of("shape", "none", "ampl", 1),
                "nerveStimulus", Map.of("PTN", Map.of("pulseWidht", 0.5)),
                "positionJoint", Map.of("stifness", 20),
                "tractStd", Map.of("DT:CM_ext", 2)));

        assertThat(ScenarioValidator.validate(legacyScenario(legacy))).containsExactlyInAnyOrder(
                "legacy.settings.jointAngleSignal.ampl: unknown key (did you mean amp?)",
                "legacy.settings.nerveStimulus.PTN.pulseWidht: unknown key (did you mean pulseWidth?)",
                "legacy.settings.positionJoint.stifness: unknown key (did you mean stiffness?)");
    }

    /**
     * The entries of the maps of the settings name things in the tables, and {@code apply} skips an
     * entry that matches nothing. Each kind is checked against what the scenario has: a tract that
     * does not exist, a neuron that is not a tract, an afferent, a motoneuron pool, a motor unit
     * type, a synapse, a nerve. The right names of the same scenario pass.
     */
    @Test
    void entriesOfTheSettingsThatMatchNothingInTheTablesAreReported() {
        Map<String, Object> legacy = publicLegacy("legacy-soleus-contraction");
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("tractStd", Map.of("DT:CM_ex", 2));
        settings.put("tractSeries", Map.of("MG:S", List.of(List.of(0, 0), List.of(10, 1))));
        settings.put("afferentGammaOrder", Map.of("SOL:Ia", 10));
        settings.put("axonConductionBlock", Map.of("SOLL", 0.1));
        settings.put("motorUnitForce", Map.of("MG:SS", List.of(1, 1, 1, 1)));
        settings.put("muscleFatigue", Map.of("MG:FFF", 0.0186));
        settings.put("synapseDistanceDecay", Map.of("nothing>MG:x", 1));
        settings.put("storedNeurons", Map.of("IN_ext:RC", List.of(1, 2)));
        settings.put("nerveStimulus", Map.of("PTM", Map.of("pulseWidth", 0.5)));
        settings.put("persistentSodium", Map.of("SOL:SS", Map.of("to", 0.5)));
        settings.put("motoneuronLoss", Map.of("SOLL", 0.1));
        settings.put("reinnervation", Map.of("SOLL", 0.5));
        settings.put("reinnervationRule", Map.of("SOLL", "neighbors"));
        settings.put("recurrentDischarge", Map.of("SOLL", 0.02));
        settings.put("fasciculationRate", Map.of("SOLL", 0.05));
        settings.put("fasciculationOrigin", Map.of("SOLL", "proximal"));
        settings.put("tractSizeWeight", Map.of("SOLL", 1.75));
        settings.put("persistentModulation", Map.of("SOLL", 1.5));
        settings.put("afferentLoss", Map.of("SOL:Iaa", 0.3));
        settings.put("presynapticInhibition", Map.of("Ia>SOLL", Map.of("source", "TA:Ia", "gain", 0.5, "latency", 1, "tau", 100)));
        settings.put("axonVelocityDistribution", Map.of("SOL:S", Map.of("mean", 18, "sd", 7.4, "min", 5, "max", 40)));
        settings.put("tractOrderSeries", Map.of("DT:CM_ex", List.of(List.of(0, 10))));
        settings.put("tractSynapticDelay", Map.of("DT:CM_ex", 3));
        settings.put("muapModel", Map.of("SOLL", "fortran"));
        settings.put("muapFirstOrderFraction", Map.of("SOLL", 0.85));
        settings.put("hillActivation", Map.of("SOLL", "raikova"));
        settings.put("hillAcceleration", Map.of("SOLL", "fortran"));
        settings.put("momentArmScale", Map.of("SOLL", 1.25));
        settings.put("hillShortRangeStiffness", Map.of("SOLL", List.of(280, 0.0057, 100)));
        settings.put("hillCompression", Map.of("SOLL", List.of(0.020, 21, 0.70)));
        settings.put("emgCrosstalk", Map.of("MG>SOL", 0.1, "SOL>SOL", 0.1));
        legacy.put("settings", settings);

        assertThat(ScenarioValidator.validate(legacyScenario(legacy))).containsExactlyInAnyOrder(
                "legacy.settings.persistentSodium.SOL:SS: not in this scenario (did you mean SOL:S?)",
                "legacy.settings.motoneuronLoss.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.reinnervation.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.reinnervationRule.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.recurrentDischarge.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.fasciculationRate.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.fasciculationOrigin.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.tractSizeWeight.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.persistentModulation.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.afferentLoss.SOL:Iaa: not in this scenario (did you mean SOL:Ia?)",
                "legacy.settings.presynapticInhibition.Ia>SOLL: not in this scenario (did you mean Ia>SOL?)",
                "legacy.settings.axonVelocityDistribution.SOL:S: not in this scenario (did you mean SOL?)",
                "legacy.settings.tractOrderSeries.DT:CM_ex: not in this scenario (did you mean DT:CM_ext?)",
                "legacy.settings.tractSynapticDelay.DT:CM_ex: not in this scenario (did you mean DT:CM_ext?)",
                "legacy.settings.muapModel.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.muapFirstOrderFraction.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.hillActivation.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.hillAcceleration.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.momentArmScale.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.hillShortRangeStiffness.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.hillCompression.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.emgCrosstalk.SOL>SOL: not in this scenario",
                "legacy.settings.tractStd.DT:CM_ex: not in this scenario (did you mean DT:CM_ext?)",
                "legacy.settings.tractSeries.MG:S: not in this scenario",
                "legacy.settings.axonConductionBlock.SOLL: not in this scenario (did you mean SOL?)",
                "legacy.settings.motorUnitForce.MG:SS: not in this scenario (did you mean MG:S?)",
                "legacy.settings.muscleFatigue.MG:FFF: not in this scenario (did you mean MG:FF?)",
                "legacy.settings.synapseDistanceDecay.nothing>MG:x: not in this scenario",
                "legacy.settings.nerveStimulus.PTM: not in this scenario (did you mean PTN?)");
    }

    /** {@code LegacySettings.apply} reads these only when they are objects, and skips anything else. */
    /**
     * A table that cannot be read was reported only when the run started, or not at all: an empty name
     * in the descending commands left the network with no neurons (issue #208).
     */
    @Test
    void aTableThatCannotBeReadIsReported() {
        Map<String, Object> legacy = publicLegacy("legacy-stretch-reflex");
        setCell(legacy, "DESCENDING_COMMANDS", "CD_NEURON_TYPE", null);
        assertThat(ScenarioValidator.validate(legacyScenario(legacy)))
                .containsExactly("legacy.tables: DESCENDING_COMMANDS.CD_NEURON_TYPE cannot be empty");

        legacy = publicLegacy("legacy-stretch-reflex");
        setCell(legacy, "MOTORUNIT_TYPE", "TAU_FORCE1", "fast");
        assertThat(ScenarioValidator.validate(legacyScenario(legacy)))
                .containsExactly("legacy.tables: not a number in MOTORUNIT_TYPE.TAU_FORCE1: fast");
    }

    private static void setCell(Map<String, Object> legacy, String table, String column, Object value) {
        Map<String, Object> t = map(map(legacy.get("tables")).get(table));
        list(list(t.get("rows")).get(1)).set(list(t.get("columns")).indexOf(column), value);
    }

    @Test
    void aSettingThatShouldBeAnObjectAndIsNotIsReported() {
        Map<String, Object> legacy = new LinkedHashMap<>(CONFIG);
        legacy.put("settings", Map.of("tractStd", 2, "nerveStimulus", Map.of("PTN", 0.5)));

        assertThat(ScenarioValidator.validate(legacyScenario(legacy))).containsExactlyInAnyOrder(
                "legacy.settings.tractStd: must be an object",
                "legacy.settings.nerveStimulus.PTN: must be an object");
    }

    /** The keys and the format of the field itself, which used to fail only when the scenario ran. */
    @Test
    void theKeysAndTheFormatOfTheLegacyFieldAreChecked() {
        assertThat(ScenarioValidator.validate(legacyScenario(Map.of(
                "format", "remoto-legacy-db/2", "setings", Map.of()))))
                .containsExactlyInAnyOrder(
                        "legacy.setings: unknown key (did you mean settings?)",
                        "legacy.format: unsupported format \"remoto-legacy-db/2\" (expected remoto-legacy-db/1)");
        assertThat(ScenarioValidator.validate(legacyScenario(Map.of("tables", Map.of()))))
                .containsExactly("legacy.format: required (remoto-legacy-db/1)");
        assertThat(ScenarioValidator.validate(legacyScenario(Map.of("format", "remoto-legacy-db/1", "tables", 1))))
                .containsExactly("legacy.tables: must be an object");
    }

    static Stream<Path> publicScenarios() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /** The strict names must not refuse anything already published. */
    @ParameterizedTest
    @MethodSource("publicScenarios")
    void everyPublicScenarioValidates(Path file) {
        assertThat(ScenarioValidator.validate(MAPPER.readValue(file.toFile(), Scenario.class))).isEmpty();
    }

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** The legacy field of a public scenario, as a mutable copy. */
    private static Map<String, Object> publicLegacy(String id) {
        Map<String, Object> scenario = map(MAPPER.readValue(SCENARIOS.resolve(id + ".json").toFile(), Map.class));
        return map(scenario.get("legacy"));
    }

    private static Scenario legacyScenario(Map<String, Object> legacy) {
        return new Scenario(null, "ok", "", 1, 1, 100, 0.05, Scenario.ENGINE_LEGACY, legacy);
    }

    private static Map<String, Object> tables(Map<String, Object> tables) {
        return Map.of("format", "remoto-legacy-db/1", "tables", tables);
    }

    private static Map<String, Object> table(List<String> columns) {
        return Map.of("columns", columns, "rows", List.of());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object value) {
        return (List<Object>) value;
    }

    private static long steps(double durationMs, double stepMs) {
        return new Scenario(null, "p", "", 1, 1, durationMs, stepMs, Scenario.ENGINE_LEGACY, CONFIG).totalSteps();
    }
}
