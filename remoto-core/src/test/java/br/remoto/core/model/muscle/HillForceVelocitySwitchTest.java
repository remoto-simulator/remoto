package br.remoto.core.model.muscle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A relação força-velocidade do músculo de Hill troca da fórmula do encurtamento para a do alongamento em
 * 0, como nas fontes dela (motor {@code hfv1}, issue #240).
 *
 * <p>Cheng, Brown e Loeb (2000, Tabela 1) e Elias (2013, equação 15) usam a fórmula do alongamento para
 * V &gt; 0. Até o motor {@code inj1} a troca era em 0,1 L0/s, como no ReMoto_AIDP em Fortran: uma fibra
 * que se alongava devagar tinha a força da fórmula do encurtamento, a força pulava de 4 a 10% em 0,1 e o
 * músculo oscilava ali de um passo para o outro, com a aceleração que o fuso recebe chegando a 131 m/s².
 */
class HillForceVelocitySwitchTest {

    private static final double[] COMPRIMENTOS = {0.8, 0.9, 1.0, 1.1, 1.2};

    /** As constantes do alongamento na fonte: lentas (av0, av1, av2, bv) e rápidas (av0, bv). */
    private static double fonteLentas(double l, double v) {
        return (0.35 - (-4.70 + 8.41 * l - 5.34 * l * l) * v) / (0.35 + v);
    }

    private static double fonteRapidas(double v) {
        return (0.69 + 1.53 * v) / (0.69 + v);
    }

    @Test
    void asDuasFormulasSeEncontramEmZero() {
        for (boolean lenta : new boolean[] {true, false}) {
            for (double l : COMPRIMENTOS) {
                assertThat(HillMuscle.forceVelocity(l, 0, lenta)).isEqualTo(1.0);
                assertThat(HillMuscle.forceVelocity(l, 1e-12, lenta)).isCloseTo(1.0, within(1e-10));
                assertThat(HillMuscle.forceVelocity(l, -1e-12, lenta)).isCloseTo(1.0, within(1e-10));
            }
        }
    }

    @Test
    void naoHaSaltoEmNenhumaVelocidade() {
        double dv = 1e-4;
        for (boolean lenta : new boolean[] {true, false}) {
            for (double l : COMPRIMENTOS) {
                double anterior = HillMuscle.forceVelocity(l, -2, lenta);
                for (int i = 1; i <= 40000; i++) {
                    double v = -2 + i * dv;
                    double f = HillMuscle.forceVelocity(l, v, lenta);
                    assertThat(Math.abs(f - anterior))
                            .as("a força não pula em %.4f L0/s (comprimento %.1f, %s): com a troca em 0,1 "
                                    + "ela pulava de 0,016 a 0,108 ali", v, l, lenta ? "lentas" : "rápidas")
                            .isLessThan(6e-4);
                    assertThat(f).as("e cresce com a velocidade de alongamento").isGreaterThan(anterior);
                    anterior = f;
                }
            }
        }
    }

    @Test
    void oAlongamentoLentoTemAForcaDasFontes() {
        double[] velocidades = {0.02, 0.05, 0.10};
        double[] lentasNoOtimo = {1.034, 1.079, 1.140};
        double[] lentasEsticadas = {1.049, 1.114, 1.202};
        double[] rapidasNoOtimo = {1.015, 1.036, 1.067};
        for (int i = 0; i < velocidades.length; i++) {
            double v = velocidades[i];
            assertThat(HillMuscle.forceVelocity(1.0, v, true)).isCloseTo(lentasNoOtimo[i], within(6e-4));
            assertThat(HillMuscle.forceVelocity(1.1, v, true)).isCloseTo(lentasEsticadas[i], within(6e-4));
            assertThat(HillMuscle.forceVelocity(1.0, v, false)).isCloseTo(rapidasNoOtimo[i], within(6e-4));
            for (double l : COMPRIMENTOS) {
                assertThat(HillMuscle.forceVelocity(l, v, true)).isCloseTo(fonteLentas(l, v), within(1e-12));
                assertThat(HillMuscle.forceVelocity(l, v, false)).isCloseTo(fonteRapidas(v), within(1e-12));
            }
        }
    }

    @Test
    void aInclinacaoMudaEmZeroComoNasFontes() {
        double h = 1e-7;
        double antes = (1 - HillMuscle.forceVelocity(1.0, -h, true)) / h;
        double depois = (HillMuscle.forceVelocity(1.0, h, true) - 1) / h;
        assertThat(antes).as("lentas, encurtando: (1 + cv0 + cv1)/|Vmax|").isCloseTo(0.873, within(2e-3));
        assertThat(depois).as("lentas, alongando: (1 − av0 − av1 − av2)/bv").isCloseTo(1.800, within(2e-3));
    }

    /**
     * O sóleo sozinho com o seu tendão, ativação constante de 0,30 e passo de 0,05 ms, esticado a 0,02 m/s:
     * a fibra passa por 0,1 L0/s durante a rampa. Com a troca em 0,1 a aceleração chegava a 131 m/s² ali,
     * alternando de sinal entre passos; com a troca em 0 ela não passa de 0,6.
     */
    @Test
    void aRampaLentaNaoFazOMusculoOscilar() {
        double[] rampa = rampaLenta(0.05);
        assertThat(rampa[0]).as("a maior aceleração do músculo (m/s²)").isLessThan(1.0);
        assertThat(rampa[1]).as("a fibra passou por 0,1 L0/s na rampa").isGreaterThan(0.1);
        assertThat(rampa[2]).as("a aceleração não alterna de sinal passo a passo").isLessThan(0.001);
    }

    /**
     * A inclinação da força muda em 0, e o passo semi-implícito a toma no começo de cada passo. Com meio
     * passo a força do tendão no fim da rampa é a mesma.
     */
    @Test
    void aRampaLentaConvergeComMeioPasso() {
        double[] passo = rampaLenta(0.05);
        double[] meio = rampaLenta(0.025);
        assertThat(meio[3]).as("força do tendão no fim da rampa (N)").isCloseTo(passo[3], within(passo[3] * 5e-5));
        assertThat(meio[0]).isLessThan(1.0);
    }

    /** Maior |aceleração|, maior velocidade da fibra (L0/s), fração de passos com troca de sinal e força final. */
    private static double[] rampaLenta(double passo) {
        MotorUnit[] unidades = unidades(0.30);
        double[] forcaDoTendao = {0};
        HillMuscle musculo = new HillMuscle("SOL", unidades,
                new HillMuscle.Parameters(0.049, 28.3, 0.28, 3586, 0.526, 0.005, 5), passo, passo,
                () -> forcaDoTendao[0]);
        musculo.setInitialLengthNorm();
        Tendon tendao = new Tendon(3586, 0.28, 27.8, 0.0047, 0.964);

        double maiorAceleracao = 0;
        double maiorVelocidade = 0;
        double anterior = 0;
        int trocas = 0;
        int contados = 0;
        int passos = (int) Math.round(1500 / passo);
        for (int i = 0; i < passos; i++) {
            double t = i * passo;
            double comprimento = 0.32 + (t > 1000 ? Math.min(0.02 * (t - 1000) / 1000, 0.0087) : 0);
            tendao.step(t, comprimento, musculo.length(), musculo.pennationAngle());
            forcaDoTendao[0] = tendao.force();
            musculo.step(t);
            if (t > 900) {
                double a = musculo.acceleration();
                maiorAceleracao = Math.max(maiorAceleracao, Math.abs(a));
                maiorVelocidade = Math.max(maiorVelocidade, musculo.velocity() / 0.049);
                if (Math.abs(a) > 0.01 && a * anterior < 0) {
                    trocas++;
                }
                anterior = a;
                contados++;
            }
        }
        return new double[] {maiorAceleracao, maiorVelocidade, (double) trocas / contados, tendao.force()};
    }

    /** Quarenta unidades, metade S e metade FR, das quais uma fração dispara a 50 Hz, fora de fase. */
    private static MotorUnit[] unidades(double ativas) {
        int n = 40;
        int ligadas = (int) Math.round(ativas * n);
        MotorUnit[] unidades = new MotorUnit[n];
        for (int i = 0; i < n; i++) {
            boolean ativa = (i % 2 == 0 ? i / 2 : i / 2 + n / 2) < ligadas;
            double atraso = 20.0 * ((i * 7) % n) / n;
            unidades[i] = new MotorUnit(i + 1, i % 2 == 0 ? "S" : "FR", "U" + (i + 1), new MotorUnit.EndPlate() {
                @Override
                public int size() {
                    return ativa ? 200 : 0;
                }

                @Override
                public double spike(int j) {
                    return 1 + atraso + 20.0 * j;
                }
            });
            unidades[i].setGpeak(3);
            unidades[i].setTpeak(100);
            unidades[i].setTwTet(2.5);
            unidades[i].setB(1.5);
        }
        return unidades;
    }
}
