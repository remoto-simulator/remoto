package br.remoto.web.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A divisão dos núcleos entre as simulações em andamento.
 *
 * <p>O defeito que isto fecha: a conta antiga dividia os núcleos pelo número de <i>slots</i>, que
 * no padrão é o próprio número de núcleos — então cada simulação recebia uma thread mesmo com a
 * máquina inteira livre, que é o caso de longe mais comum num servidor de uso acadêmico.
 */
class SimulationThreadsTest {

    private static final int CORES = Runtime.getRuntime().availableProcessors();

    /** Padrões, como o Spring os liga: tudo em 0. */
    private static RemotoProperties.Simulation padrao() {
        return new RemotoProperties.Simulation(0, 2, 20, 20, 200, 0, 0.8);
    }

    private static RemotoProperties.Simulation comSlots(int slots, int threadsPerRun) {
        return new RemotoProperties.Simulation(slots, 2, 20, 20, 200, threadsPerRun, 0.8);
    }

    @Test
    void sozinhaUmaSimulacaoUsaAMaquinaToda() {
        assertThat(padrao().threadsFor(1)).isEqualTo(CORES);
    }

    @Test
    void comTodosOsSlotsOcupadosCadaUmaFicaComASuaFatia() {
        RemotoProperties.Simulation props = comSlots(4, 0);

        assertThat(props.threadsFor(4)).isEqualTo(Math.max(1, CORES / 4));
    }

    @Test
    void aDivisaoNaoCresceComAFilaAlemDosSlots() {
        RemotoProperties.Simulation props = comSlots(2, 0);

        // 'running' nunca passa de slots, mas se passar a conta não pode piorar além disso
        assertThat(props.threadsFor(100)).isEqualTo(props.threadsFor(2));
    }

    @Test
    void nuncaMenosDeUmaThread() {
        RemotoProperties.Simulation props = comSlots(1024, 0);

        assertThat(props.threadsFor(1024)).isEqualTo(1);
    }

    @Test
    void zeroOuNegativoEmAndamentoContaComoUma() {
        assertThat(padrao().threadsFor(0)).isEqualTo(CORES);
        assertThat(padrao().threadsFor(-3)).isEqualTo(CORES);
    }

    @Test
    void configuradoExplicitamenteMandaEmQualquerCarga() {
        RemotoProperties.Simulation props = comSlots(0, 3);

        assertThat(props.threadsFor(1)).isEqualTo(3);
        assertThat(props.threadsFor(64)).isEqualTo(3);
    }

    @Test
    void maisSimulacoesNuncaDaoMaisThreadsACadaUma() {
        RemotoProperties.Simulation props = padrao();

        for (int running = 1; running < 64; running++) {
            assertThat(props.threadsFor(running + 1))
                    .as("threads com %d em andamento não podem passar das de %d", running + 1, running)
                    .isLessThanOrEqualTo(props.threadsFor(running));
        }
    }
}
