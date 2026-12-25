package br.remoto.core.model.channel;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Os canais de pulso seguem soluções fechadas: no pulso a comporta sobe para 1 com taxa alpha,
 * fora dele cai para 0 com taxa beta, sempre a partir do valor no instante da última troca.
 */
class PulseChannelTest {

    private static final double GMAX = 2.0;
    private static final double E = -10.0;
    private static final double PULSE = 0.6;
    private static final double ALPHA = 22.0;
    private static final double BETA = 4.0;

    @Test
    void semDisparoOPotassioFicaFechado() {
        GatedChannel k = GatedChannel.fastPotassium(GMAX, E, PULSE, ALPHA, BETA);

        assertThat(k.value(5)).isZero();
        assertThat(k.current(5, -70)).isZero();
    }

    @Test
    void oPotassioAbreNoPulsoEFechaDepois() {
        GatedChannel k = GatedChannel.fastPotassium(GMAX, E, PULSE, ALPHA, BETA);
        k.start(10);

        double n = 1 - Math.exp(-ALPHA * 0.3);
        assertThat(k.value(10.3)).isCloseTo(GMAX * Math.pow(n, 4), within(1e-12));
        assertThat(k.current(10.3, -70)).isCloseTo(GMAX * Math.pow(n, 4) * (E + 70), within(1e-12));

        // the pulse ends at 10.6, whatever the instants asked for, and the gate falls from what it was there
        double end = 1 - Math.exp(-ALPHA * PULSE);
        assertThat(k.value(10.7)).isCloseTo(GMAX * Math.pow(end * Math.exp(-BETA * 0.1), 4), within(1e-12));
        assertThat(k.value(11.7)).isCloseTo(GMAX * Math.pow(end * Math.exp(-BETA * 1.1), 4), within(1e-12));
    }

    @Test
    void theConductanceDoesNotDependOnTheInstantsAskedFor() {
        // two spikes within a step of 0.05 ms, known only at its end, as the soma gives them (issue #219)
        GatedChannel coarse = GatedChannel.slowPotassium(GMAX, E, PULSE, 1.5, 0.05);
        GatedChannel fine = GatedChannel.slowPotassium(GMAX, E, PULSE, 1.5, 0.05);
        for (GatedChannel k : new GatedChannel[] {coarse, fine}) {
            double step = k == coarse ? 0.05 : 0.001;
            double last = 0;
            for (double spike : new double[] {1.013, 6.037}) {
                while (last < spike) {
                    last += step;
                    k.value(last);
                }
                k.start(spike);
            }
        }
        for (double t = 6.1; t < 40; t += 0.7) {
            assertThat(coarse.value(t)).as("at %s ms", t).isCloseTo(fine.value(t), within(1e-12));
        }
    }

    @Test
    void theSustainedCurrentOpensAndClosesAtTheInstantsGiven() {
        GatedChannel ca = GatedChannel.calcium(GMAX, 140, PULSE, 0.008, 0.014);
        ca.value(10);
        assertThat(ca.hold(9.98, true)).isTrue();
        assertThat(ca.value(30)).isCloseTo(GMAX * (1 - Math.exp(-0.008 * 20.02)), within(1e-12));
        assertThat(ca.hold(29.99, false)).isFalse();
        assertThat(ca.value(50)).isCloseTo(
                GMAX * (1 - Math.exp(-0.008 * 20.01)) * Math.exp(-0.014 * 20.01), within(1e-12));
    }

    /** A membrane is measured many times, with a reset before each run (issue #219). */
    @Test
    void aChannelThatWasUsedAndResetIsLikeANewOne() {
        SodiumChannel used = new SodiumChannel(GMAX, 120, PULSE, 22, 13, 0.5, 4);
        used.start(200);
        used.value(230);
        used.reset();
        SodiumChannel fresh = new SodiumChannel(GMAX, 120, PULSE, 22, 13, 0.5, 4);
        for (SodiumChannel na : new SodiumChannel[] {used, fresh}) {
            na.value(0.25);
            na.start(0.31);
        }
        for (double t = 0.35; t < 3; t += 0.05) {
            assertThat(used.value(t)).as("at %s ms", t).isEqualTo(fresh.value(t));
        }
    }

    @Test
    void oSodioAtivaEInativaNoMesmoPulso() {
        SodiumChannel na = new SodiumChannel(GMAX, 50, PULSE, ALPHA, BETA, 0.5, 2.0);
        na.value(10); // h relaxa para 1 desde t = 0, como no original
        na.start(10);

        double m = 1 - Math.exp(-ALPHA * 0.2);
        double h = (1 - Math.exp(-0.5 * 10)) * Math.exp(-2.0 * 0.2);
        assertThat(na.value(10.2)).isCloseTo(GMAX * m * m * m * h, within(1e-12));
        assertThat(na.lastValue()).isEqualTo(na.value(10.2));
    }

    @Test
    void oCalcioEhLinearNaComporta() {
        GatedChannel ca = GatedChannel.calcium(GMAX, 140, PULSE, ALPHA, BETA);
        ca.start(0);

        assertThat(ca.value(0.4)).isCloseTo(GMAX * (1 - Math.exp(-ALPHA * 0.4)), within(1e-12));

        ca.reset();
        assertThat(ca.lastValue()).isZero();
    }
}
