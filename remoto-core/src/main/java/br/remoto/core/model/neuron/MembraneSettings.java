package br.remoto.core.model.neuron;

/**
 * Parâmetros da simulação que a membrana lê a cada passo, como o código original lia do objeto
 * de parâmetros avulsos: o passo de integração e as frações dele usadas no Runge-Kutta, o ganho da
 * corrente persistente de cálcio e o período refratário do soma dos motoneurônios.
 */
public interface MembraneSettings {

    /** Passo de integração h (ms). */
    double step();

    /** h/2 (ms). */
    double stepByTwo();

    /** h/6 (ms). */
    double stepBySix();

    /**
     * The end of the step that starts at {@code t}, one of the instants {@code k h} of the simulation: exactly the start
     * of the next one, {@code (k + 1) h}, and not {@code t + h}, which in three steps out of ten is another number by a
     * rounding. What was computed at the end of a step then serves for the start of the next (issue #253).
     */
    default double endOfStep(double t) {
        double step = step();
        return step * (Math.rint(t / step) + 1);
    }

    /** Ganho γ da corrente persistente de cálcio do dendrito; 0 desliga a PIC. */
    double gammaCa();

    /** Período refratário do soma dos motoneurônios (ms). */
    double motoneuronSomaRefractoryPeriod();
}
