package br.remoto.core.model.random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The gradient that spreads a parameter along a pool, and the noise added to it.
 *
 * <p>It had no test at all, and the noise is the path of a parameter that no public scenario turns on
 * ({@code axonVelocitySTD}, zero in all of them on 2026-12-22). What matters most here is the
 * <b>contract of units</b>: the fourth argument of {@link Gradient#linearWithNoise} is a
 * <b>coefficient of variation</b>, multiplied by the value to give the standard deviation — and not a
 * standard deviation in the unit of the parameter, as the name {@code axonVelocitySTD} suggests.
 * Whoever passes 3.3 expecting "3.3 m/s" gets a deviation of 3.3 × 60 ≈ 198 m/s.
 */
class GradientTest {

    @AfterEach
    void limpa() {
        Rng.reset();
    }

    @Test
    void interpolaDoPrimeiroAoUltimoDoPool() {
        assertThat(Gradient.linear(10, 20, 0)).isEqualTo(10);
        assertThat(Gradient.linear(10, 20, 1)).isEqualTo(20);
        assertThat(Gradient.linear(10, 20, 0.5)).isEqualTo(15);
    }

    @Test
    void faixaDecrescenteParteDoMaiorValor() {
        // como no original: v2 não maior que v1 inverte o sentido em vez de dar faixa vazia
        assertThat(Gradient.linear(20, 10, 0)).isEqualTo(20);
        assertThat(Gradient.linear(20, 10, 1)).isEqualTo(10);
        assertThat(Gradient.linear(20, 10, 0.25)).isEqualTo(17.5);
    }

    @Test
    void valorNegativoViraZero() {
        assertThat(Gradient.linear(-5, -1, 0)).isZero();
        assertThat(Gradient.linear(10, -10, 1)).isZero();
    }

    @Test
    void semVariacaoOValorEhExatamenteODoGradiente() {
        Rng.seed(17);

        assertThat(Gradient.linearWithNoise(55, 66, 0.5, 0)).isEqualTo(Gradient.linear(55, 66, 0.5));
    }

    @Test
    void semVariacaoOsSorteiosAindaSaoConsumidos() {
        // 12 uniformes por amostra (Irwin-Hall), com variação ou sem: ligar o parâmetro não
        // desloca a sequência de sorteios, e portanto não muda o resto da simulação por tabela
        Rng.seed(17);
        Gradient.linearWithNoise(55, 66, 0.5, 0);
        double depoisDeComVariacaoZero = Rng.random();

        Rng.seed(17);
        Gradient.linearWithNoise(55, 66, 0.5, 0.1);
        double depoisDeComVariacao = Rng.random();

        assertThat(depoisDeComVariacaoZero).isEqualTo(depoisDeComVariacao);
    }

    @Test
    void oQuartoArgumentoEhCoeficienteDeVariacaoENaoDesvioPadrao() {
        double valor = Gradient.linear(55, 66, 0.5);   // 60,5
        double cv = 0.1;

        Rng.seed(17);
        double[] amostras = new double[4000];
        for (int i = 0; i < amostras.length; i++) {
            amostras[i] = Gradient.linearWithNoise(55, 66, 0.5, cv);
        }

        double media = 0;
        for (double a : amostras) {
            media += a;
        }
        media /= amostras.length;

        double soma2 = 0;
        for (double a : amostras) {
            soma2 += (a - media) * (a - media);
        }
        double desvio = StrictMath.sqrt(soma2 / (amostras.length - 1));

        // o desvio sai em torno de valor × cv, e NÃO em torno de cv
        assertThat(media).isCloseTo(valor, org.assertj.core.data.Offset.offset(0.3));
        assertThat(desvio).as("desvio-padrão esperado ≈ valor × cv = %.2f", valor * cv)
                .isCloseTo(valor * cv, org.assertj.core.data.Offset.offset(valor * cv * 0.1));
    }

    @Test
    void aDispersaoCresceComOCoeficiente() {
        assertThat(desvioCom(0.02)).isLessThan(desvioCom(0.2));
    }

    private static double desvioCom(double cv) {
        Rng.seed(17);
        int n = 2000;
        double[] amostras = new double[n];
        for (int i = 0; i < n; i++) {
            amostras[i] = Gradient.linearWithNoise(55, 66, 0.5, cv);
        }
        double media = 0;
        for (double a : amostras) {
            media += a;
        }
        media /= n;
        double soma2 = 0;
        for (double a : amostras) {
            soma2 += (a - media) * (a - media);
        }
        return StrictMath.sqrt(soma2 / (n - 1));
    }
}
