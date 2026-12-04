package br.remoto.core.scenario;

import org.junit.jupiter.api.Test;

import java.util.Map;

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
                "name: obrigatório",
                "schemaVersion: esperado 1",
                "durationMs: deve ser maior que zero",
                "stepMs: deve ser maior que zero",
                "legacy: obrigatório (a configuração do modelo)");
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
                .containsExactly("engine: motor desconhecido \"remoto2\" (disponíveis: legacy)");
    }

    /**
     * The field is optional: missing or blank, {@link Scenario#engineOrDefault()} returns
     * {@value Scenario#ENGINE_LEGACY}. Validating the identifier must not turn that omission into
     * an error, because the 45 public scenarios and every scenario exported before this field
     * existed depend on the default.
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
                "name: obrigatório",
                "durationMs: deve ser maior que zero",
                "engine: motor desconhecido \"nenhum\" (disponíveis: legacy)");
    }

    private static long steps(double durationMs, double stepMs) {
        return new Scenario(null, "p", "", 1, 1, durationMs, stepMs, Scenario.ENGINE_LEGACY, CONFIG).totalSteps();
    }
}
