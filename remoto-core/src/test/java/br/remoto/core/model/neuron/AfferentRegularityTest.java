package br.remoto.core.model.neuron;

import br.remoto.core.model.random.Rng;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A irregularidade do disparo de uma fibra aferente vem da ordem do processo gama, e não do passo
 * de integração.
 *
 * <p><b>Por que este teste existe.</b> {@code AfferentFiber.generate} sorteia um gaussiano a cada
 * passo e o integra:
 *
 * <pre>
 * lambda = (rate - recruitmentThreshold) + Draws.gaussian(MINIMAL_FIRING, 0.1 * MINIMAL_FIRING);
 * yInt  += lambda * (step / 1000);
 * </pre>
 *
 * <p>Ruído re-sorteado a cada passo e integrado tem amplitude proporcional a √h, então à primeira
 * vista a irregularidade do aferente dependeria do passo. <b>Não depende</b>, e a razão é de
 * magnitude: num intervalo entre disparos, o desvio que esse termo acrescenta ao acumulador é de
 * 5,4 × 10⁻⁴ contra 0,200 da variabilidade do limiar gama de ordem 25 — <b>371 vezes menor</b>.
 *
 * <p>Isto importa além da curiosidade: foi medindo esta fibra isolada que se estabeleceu que o
 * gerador aferente está correto, e que o CV2 de 0,62 observado para os Ia dentro da rede é
 * <b>modulação de taxa pelo fuso</b>, não defeito do processo. Sem este teste, a próxima pessoa a
 * medir o CV2 na rede chega de novo à conclusão errada. Ver
 * {@code campanha/ACHADOS-PARA-OS-AUTORES.md}, seção 2.7 (a ordem gama dos aferentes).
 */
class AfferentRegularityTest {

    /** A ordem gama do Ia no original; o CV teórico do intervalo é 1/√25 = 0,200. */
    private static final double ORDEM_IA = 25;
    private static final double TAXA_HZ = 50;
    private static final double DURACAO_MS = 50_000;

    @Test
    void oCvDoIntervaloVemDaOrdemGamaENaoDoPasso() {
        double[] cvs = new double[3];
        double[] passos = {0.2, 0.05, 0.0125};

        for (int i = 0; i < passos.length; i++) {
            cvs[i] = cv(disparos(passos[i]));
            assertThat(cvs[i])
                    .as("CV do intervalo com passo %s ms: tem de ficar perto de 1/√%s = %.3f, que "
                            + "é o do processo gama, e não de outro valor", passos[i], ORDEM_IA,
                            1 / Math.sqrt(ORDEM_IA))
                    .isBetween(0.10, 0.25);
        }

        double menor = Math.min(cvs[0], Math.min(cvs[1], cvs[2]));
        double maior = Math.max(cvs[0], Math.max(cvs[1], cvs[2]));
        assertThat((maior - menor) / menor)
                .as("o CV não pode depender do passo: medido %.4f, %.4f e %.4f para passos de "
                        + "0,2, 0,05 e 0,0125 ms. Se este teste falhar com o CV CAINDO ao refinar, "
                        + "o ruído por passo de generate() passou a pesar — confira se "
                        + "MINIMAL_FIRING ou o desvio dele cresceram", cvs[0], cvs[1], cvs[2])
                .isLessThan(0.15);
    }

    private static double cv(double[] t) {
        assertThat(t.length).as("disparos suficientes para a estatística do intervalo").isGreaterThan(500);
        double[] isi = new double[t.length - 1];
        for (int i = 1; i < t.length; i++) {
            isi[i - 1] = t[i] - t[i - 1];
        }
        double media = 0;
        for (double x : isi) {
            media += x;
        }
        media /= isi.length;
        double var = 0;
        for (double x : isi) {
            var += (x - media) * (x - media);
        }
        return Math.sqrt(var / (isi.length - 1)) / media;
    }

    /** A fibra sozinha: sem rede, sem músculo e sem nervo, com taxa de entrada constante. */
    private static double[] disparos(double passo) {
        Rng.seed(20261129L);
        AfferentFiber fibra = new AfferentFiber(AfferentFiber.Kind.IA, settings(passo), t -> { });
        fibra.setFiringRate(() -> TAXA_HZ);
        fibra.setRecruitmentThreshold(0);
        fibra.setAxonThreshold(Double.MAX_VALUE);
        fibra.ensureCapacity(20_000);
        fibra.reset();

        for (int i = 0; i * passo <= DURACAO_MS; i++) {
            fibra.generate(i * passo, 0);
        }
        return fibra.axonSpikeTimes();
    }

    private static AfferentSettings settings(double passo) {
        return new AfferentSettings() {
            @Override
            public double step() {
                return passo;
            }

            @Override
            public double afferentAxonRefractoryPeriod() {
                return 5;
            }
        };
    }
}
