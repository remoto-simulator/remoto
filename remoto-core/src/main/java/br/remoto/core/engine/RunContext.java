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

    /**
     * Where the engine may write the stored series of this run while it lasts (a temporary file,
     * deleted at the end); null, the default, for the system's temporary directory.
     *
     * <p>The series are written to disk during the run so that memory does not grow with the
     * simulated time ({@code SpillScope}). A host that has a directory of its own for the run
     * should give it: some systems keep {@code /tmp} in memory, and there the file would take the
     * memory it is meant to free.
     */
    default java.nio.file.Path scratchDir() {
        return null;
    }

    /**
     * The groups of outputs that this run does not save; none, the default, saves everything. It
     * changes what is written, never what is computed ({@link OutputGroup}).
     */
    default java.util.Set<OutputGroup> leftOut() {
        return java.util.Set.of();
    }

    default void checkCancelled() {
        if (isCancelled()) {
            throw new SimulationCancelledException();
        }
    }
}
