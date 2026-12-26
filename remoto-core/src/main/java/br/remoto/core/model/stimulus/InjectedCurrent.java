package br.remoto.core.model.stimulus;

import br.remoto.core.model.signal.Modulation;

/**
 * Corrente injetada num compartimento de um neurônio: uma amplitude fixa mais um sinal modulante.
 *
 * @param imax amplitude fixa (nA)
 * @param signal o sinal somado à amplitude; null = nenhum
 */
public record InjectedCurrent(double imax, Modulation signal) {

    /** Corrente (nA) em {@code t} (ms). */
    public double value(double t) {
        double i = imax;

        if (signal != null) {
            i += signal.value(t);
        }

        return i;
    }

    /**
     * What a random signal is worth during the step from {@code t} to {@code end} (ms), for {@link #value(double, double)}:
     * one draw. With any other signal, or none, it is 0 and nothing is drawn.
     */
    public double draw(double t, double end) {
        return signal != null && signal.isDrawn() ? signal.draw(t, end) : 0;
    }

    /**
     * The current (nA) at {@code t} (ms), an instant of the step whose draw is {@code drawn}. A random signal keeps that
     * value however many times the step asks for the current; the others follow the time, as in {@link #value(double)}.
     */
    public double value(double t, double drawn) {
        return signal != null && signal.isDrawn() ? imax + signal.held(t, drawn) : value(t);
    }
}
