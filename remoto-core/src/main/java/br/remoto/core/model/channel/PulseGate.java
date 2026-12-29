package br.remoto.core.model.channel;

import br.remoto.core.model.Exponential;

/**
 * Uma comporta (m, h, n...) no modelo de pulsos: durante o pulso que segue um disparo ela relaxa
 * para 1 com taxa {@code alpha}; fora dele, para 0 com taxa {@code beta}. Cada trecho tem solução
 * fechada a partir do valor e do instante da última troca de estado.
 */
final class PulseGate {

    private final double alpha;
    private final double beta;
    /** With an impossible {@code beta} the formula ends up giving NaN, which stops the run: nothing is left out then. */
    private final boolean decays;
    private double value;
    private double v0;
    private double t0;

    PulseGate(double alpha, double beta) {
        this.alpha = alpha;
        this.beta = beta;
        this.decays = beta >= 0 && beta < Double.POSITIVE_INFINITY;
        reset();
    }

    /** Volta ao repouso. Como no original, o último valor calculado não é zerado. */
    void reset() {
        v0 = 0;
        t0 = 0;
    }

    /** Whether the gate, which is decaying, has reached 0, where it stays until the next pulse. */
    boolean atRest() {
        return value == 0 && decays;
    }

    /** Fora do pulso: decai para 0. */
    double decaying(double t) {
        // a gate at 0 stays there: the same bits without the exponential, which is most of the gates of a
        // pool, those of the motoneurons that have not fired (issue #252)
        value = v0 == 0 && decays ? 0 : v0 * Exponential.exp(-beta * (t - t0));
        return value;
    }

    /** Durante o pulso: sobe para 1. */
    double rising(double t) {
        value = 1 + (v0 - 1) * Exponential.exp(-alpha * (t - t0));
        return value;
    }

    /** O pulso começa ou termina: o trecho seguinte parte do valor atual. */
    void changeState(double t) {
        t0 = t;
        v0 = value;
    }
}
