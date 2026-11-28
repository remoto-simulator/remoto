package br.remoto.core.engine;

/** O que o motor enxerga do mundo externo durante uma execução. */
public interface RunContext {

    /** Fração concluída, de 0 a 1. */
    void progress(double fraction);

    boolean isCancelled();

    ResultSink results();

    /**
     * Quantas threads esta execução pode usar para atualizar os neurônios; 0, o padrão, deixa a
     * decisão com o motor.
     *
     * <p>Existe porque a conta depende de quem hospeda, e só ele sabe fazê-la: num servidor, de
     * quantas outras simulações estão em andamento neste instante. O motor é construído uma vez e
     * roda muitas execuções, então um número fixo nele só pode acertar um dos casos — e o que
     * acertava era o pior deles, com todos os slots ocupados.
     *
     * <p>O resultado é o mesmo, bit a bit, com qualquer valor ({@code ParallelUpdateTest}): isto
     * muda quanto a execução espera, nunca o que ela calcula.
     */
    default int threadBudget() {
        return 0;
    }

    default void checkCancelled() {
        if (isCancelled()) {
            throw new SimulationCancelledException();
        }
    }
}
