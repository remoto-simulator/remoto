package br.remoto.core.scenario;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ScenarioValidatorTest {

    private static final Map<String, Object> CONFIG = Map.of("format", "remoto-legacy-db/1");

    @Test
    void cenarioValidoNaoTemErros() {
        Scenario s = new Scenario(null, "ok", "", 1, 1, 100, 0.05, Scenario.ENGINE_LEGACY, CONFIG);

        assertThat(ScenarioValidator.validate(s)).isEmpty();
    }

    @Test
    void apontaCadaCampoInvalido() {
        Scenario s = new Scenario(null, " ", "", 99, 1, -1, 0, null, null);

        assertThat(ScenarioValidator.validate(s)).containsExactlyInAnyOrder(
                "name: obrigatório",
                "schemaVersion: esperado 1",
                "durationMs: deve ser maior que zero",
                "stepMs: deve ser maior que zero",
                "legacy: obrigatório (a configuração do modelo)");
    }

    @Test
    void limitaONumeroDePassos() {
        Scenario s = new Scenario(null, "longo", "", 1, 1, 1_000_000, 0.01, Scenario.ENGINE_LEGACY, CONFIG);

        assertThat(ScenarioValidator.validate(s)).anyMatch(e -> e.startsWith("durationMs/stepMs"));
    }

    /**
     * {@code Simulation.run} faz {@code totSteps = (int)(tFin/step)}, que trunca. Enquanto
     * {@code totalSteps()} arredondava, os dois discordavam em uma unidade sempre que a duração
     * não é múltipla exata do passo, e o validador contava um passo que o motor nunca roda.
     */
    @Test
    void aContagemDePassosEhADoMotor() {
        assertThat(passos(8.6, 0.05)).as("8,6 / 0,05 = 171,999…: trunca para 171").isEqualTo(171);
        assertThat(passos(4.3, 0.05)).as("4,3 / 0,05 = 85,999…").isEqualTo(85);
        assertThat(passos(9.1, 0.05)).as("9,1 / 0,05 = 181,999…").isEqualTo(181);
        assertThat(passos(16.2, 0.05)).as("16,2 / 0,05 = 323,999…").isEqualTo(323);
        assertThat(passos(100, 0.05)).as("múltiplo exato continua exato").isEqualTo(2000);
        assertThat(passos(5000, 0.05)).as("a duração do cenário padrão").isEqualTo(100_000);
    }

    /**
     * Antes desta verificação, um cenário que pedisse um motor inexistente passava pela validação
     * inteira e só falhava ao executar, em {@code Engines.forScenario}. O erro chegava tarde e sem
     * distinguir um identificador escrito errado de um motor que ainda não foi registrado, que são
     * problemas diferentes para quem edita o cenário. O conjunto de identificadores válidos é
     * conhecido em tempo de validação, em {@link Scenario#KNOWN_ENGINES}.
     */
    @Test
    void motorDesconhecidoEhRecusadoNaValidacao() {
        Scenario s = new Scenario(null, "ok", "", 1, 1, 100, 0.05, "remoto2", CONFIG);

        assertThat(ScenarioValidator.validate(s))
                .containsExactly("engine: motor desconhecido \"remoto2\" (disponíveis: legacy)");
    }

    /**
     * O campo é opcional: ausente ou em branco, {@link Scenario#engineOrDefault()} devolve
     * {@value Scenario#ENGINE_LEGACY}. A validação do identificador não pode transformar essa
     * omissão em erro, porque os 45 cenários públicos e todo cenário exportado antes deste campo
     * existir dependem do padrão.
     */
    @Test
    void motorAusenteOuEmBrancoCaiNoPadraoESemErro() {
        assertThat(ScenarioValidator.validate(
                new Scenario(null, "ok", "", 1, 1, 100, 0.05, null, CONFIG)))
                .as("ausente").isEmpty();
        assertThat(ScenarioValidator.validate(
                new Scenario(null, "ok", "", 1, 1, 100, 0.05, "  ", CONFIG)))
                .as("em branco").isEmpty();
    }

    /**
     * Um motor desconhecido não dispensa o resto da validação: os erros se acumulam, para que
     * quem corrigir o identificador não descubra os outros problemas um a um.
     */
    @Test
    void motorDesconhecidoNaoEscondeOsOutrosErros() {
        Scenario s = new Scenario(null, " ", "", 1, 1, -1, 0.05, "nenhum", CONFIG);

        assertThat(ScenarioValidator.validate(s)).containsExactlyInAnyOrder(
                "name: obrigatório",
                "durationMs: deve ser maior que zero",
                "engine: motor desconhecido \"nenhum\" (disponíveis: legacy)");
    }

    private static long passos(double durationMs, double stepMs) {
        return new Scenario(null, "p", "", 1, 1, durationMs, stepMs, Scenario.ENGINE_LEGACY, CONFIG).totalSteps();
    }
}
