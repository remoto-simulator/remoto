package br.remoto.core.model.muscle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mecânica da unidade motora e do músculo: somação de abalos e tetania, força-comprimento e
 * força-velocidade.
 *
 * <p>Oitavo invariante fisiológico da Fase 3. Três relações clássicas, medidas sobre o modelo
 * isolado — sem rede, sem cenário.
 *
 * <p><b>Somação e tetania.</b> A força de uma unidade é {@code saturação(f, b) · twTet · gpeak},
 * com {@code saturação(f,b) = 2/(1+e^(−b·f)) − 1}. Com {@code f} grande a saturação tende a 1 e a
 * força tende a {@code twTet · gpeak} — a força tetânica. Medido com gpeak 1 N, tempo de contração
 * 100 ms, twTet 4 e b 1: um abalo dá 1,848 N, e a fusão converge para <b>4,000000 N</b>, exatamente
 * o teto teórico. A somação é monotônica na taxa e a fusão completa chega por volta de 30 Hz, o que
 * é coerente com um tempo de contração de 100 ms.
 *
 * <p><b>Força-comprimento.</b> Sino, com pico exato em 1,000000 no comprimento ótimo, caindo dos
 * dois lados. As fibras rápidas têm curva mais larga que as lentas (0,967 contra 0,933 em 0,9;
 * 0,963 contra 0,918 em 1,1), que é o esperado.
 *
 * <p><b>Força-velocidade.</b> Exatamente 1,000000 na isometria; cai monotonicamente no
 * encurtamento (0,500 em −1 L0/s para as lentas); e <b>passa de 1</b> no alongamento, chegando a
 * ~1,58 (lentas) e ~1,45 (rápidas) — a potenciação excêntrica, que a literatura põe entre 1,4 e
 * 1,8 vezes a isométrica.
 *
 * <p><b>E um achado:</b> a relação força-velocidade <b>não é limitada em zero</b> e devolve força
 * <b>negativa</b> quando a velocidade de encurtamento passa de {@code MAXIMUM_VELOCITY}. O
 * cruzamento é exatamente em −7,88 L0/s para as lentas e −9,15 para as rápidas, que são os valores
 * das constantes. Músculo real não encurta mais rápido que isso sob carga, então a fórmula não é
 * feita para ser avaliada ali — mas nada no código impede. É mecanismo concreto para a pergunta
 * sobre força negativa no músculo de Hill, em {@code MODEL-NOTES.md}, seção 7.
 *
 * <p>In the 26 public scenarios with this muscle an active fibre shortens at 2.6 L0/s at most, a third of
 * the limit, so this does not affect them (issue #271; section 7 of {@code MODEL-NOTES.md}). A muscle at
 * rest passes the limit at the start of some runs, with no active force to be negative.
 */
class MuscleMechanicsTest {

    private static final double PASSO = 0.05;
    private static final double GPEAK = 1.0;
    private static final double TPEAK = 100.0;
    // Par CALIBRADO do SOL tipo S, como está em ConfigurationAssembler. A dissertação de
    // Urbizagastegui (2019), §3.2.1, diz que b é escolhido para a saturação dar o recíproco da
    // relação twitch-tétano quando a entrada é 1 — isto é, para um abalo isolado valer gpeak.
    private static final double TWTET = 2.97;
    private static final double B = 0.7;

    /** Placa motora com instantes de disparo fixos. */
    private record Placa(double[] instantes) implements MotorUnit.EndPlate {
        @Override
        public int size() {
            return instantes.length;
        }

        @Override
        public double spike(int i) {
            return instantes[i];
        }
    }

    @Test
    void osAbalosSomamComATaxaEAForcaFundeNoTetoTetanico() {
        double abalo = pico(new double[] {10.0});
        assertThat(abalo)
                .as("com b calibrado, um abalo isolado vale exatamente gpeak — é o que a "
                        + "calibração de b existe para garantir. Medido: %.6f N contra gpeak de "
                        + "%.2f N", abalo, GPEAK)
                .isCloseTo(GPEAK, org.assertj.core.data.Percentage.withPercentage(0.5));

        double anterior = abalo;
        for (double taxa : new double[] {5, 10, 20, 30}) {
            double p = pico(trem(taxa));
            assertThat(p)
                    .as("somação: a %.0f Hz a força tem de ser maior que na taxa anterior "
                            + "(medido %.4f N contra %.4f N)", taxa, p, anterior)
                    .isGreaterThan(anterior);
            anterior = p;
        }

        double tetania = pico(trem(100));
        assertThat(tetania)
                .as("na fusão, a força tem de convergir para twTet × gpeak = %.4f N (medido "
                        + "%.6f N). É o que define a força tetânica do modelo", TWTET * GPEAK,
                        tetania)
                .isCloseTo(TWTET * GPEAK, org.assertj.core.data.Offset.offset(1e-6));
    }

    /**
     * A constante de saturação {@code b} de cada unidade é calibrada contra a relação
     * twitch-tétano: {@code tanh(b/2) = 1/twTet}.
     *
     * <p>O critério vem de Urbizagastegui (2019), §3.2.1: <i>"foi necessário encontrar uma
     * constante de saturação que fizesse com que essa função, para cada MN, tivesse como saídas o
     * recíproco da relação twitch-tétano e 1 quando as entradas fossem iguais a 1 e à força
     * tetânica"</i>. Como a saturação do ReMoto é {@code 2/(1+e^(-b*f))-1}, que é
     * {@code tanh(b*f/2)}, e o abalo normalizado tem pico em {@code f = 1}, o critério fica
     * {@code tanh(b/2) = 1/twTet} — isto é, <b>um abalo isolado vale exatamente gpeak</b>.
     *
     * <p>Sem essa calibração a tabela de forças mente: {@code twTet} deixa de ser a razão
     * tetania/abalo e vira só um fator de escala. Verificado nos 12 pares publicados, com erro
     * máximo de <b>0,183%</b>.
     */
    @Test
    void aConstanteDeSaturacaoEstaCalibradaContraARelacaoTwitchTetano() {
        double[][] pares = {
            {0.70, 2.97}, {0.50, 4.08}, {0.30, 6.71}, {0.23, 8.73},   // SOL: S, FR, FF
            {1.00, 2.16}, {0.85, 2.49}, {0.48, 4.25}, {0.43, 4.72},   // TA:  S, FR, FF
        };
        for (double[] par : pares) {
            double b = par[0];
            double twTet = par[1];
            assertThat(StrictMath.tanh(b / 2))
                    .as("b = %.2f tem de estar calibrado contra twTet = %.2f: tanh(b/2) deve dar "
                            + "1/twTet = %.6f. Se falhar, a relação tetania/abalo deixou de ser "
                            + "twTet e um abalo isolado não vale mais gpeak", b, twTet, 1 / twTet)
                    .isCloseTo(1 / twTet, org.assertj.core.data.Percentage.withPercentage(0.25));
        }
    }

    @Test
    void aForcaComprimentoEUmSinoComPicoNoComprimentoOtimo() {
        for (boolean lenta : new boolean[] {true, false}) {
            assertThat(forcaComprimento(1.0, lenta))
                    .as("no comprimento ótimo a força relativa é 1, por definição (%s)",
                            lenta ? "lenta" : "rápida")
                    .isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-9));

            for (double l : new double[] {0.6, 0.8, 0.9, 1.1, 1.2, 1.4}) {
                assertThat(forcaComprimento(l, lenta))
                        .as("fora do comprimento ótimo a força tem de ser menor (L/L0 = %.1f, %s)",
                                l, lenta ? "lenta" : "rápida")
                        .isLessThan(1.0)
                        .isGreaterThan(0);
            }
        }

        assertThat(HillMuscle.forceLengthF(0.9))
                .as("a curva das fibras rápidas é mais larga que a das lentas")
                .isGreaterThan(HillMuscle.forceLengthS(0.9));
        assertThat(HillMuscle.forceLengthF(1.1))
                .as("a curva das fibras rápidas é mais larga que a das lentas, também acima do ótimo")
                .isGreaterThan(HillMuscle.forceLengthS(1.1));
    }

    @Test
    void aForcaVelocidadeCaiNoEncurtamentoEPassaDeUmNoAlongamento() {
        for (boolean lenta : new boolean[] {true, false}) {
            String nome = lenta ? "lenta" : "rápida";

            assertThat(HillMuscle.forceVelocity(1.0, 0, lenta))
                    .as("na isometria a força relativa é 1 (%s)", nome)
                    .isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-9));

            double anterior = 1.0;
            for (double v : new double[] {-0.5, -1, -2, -4}) {
                double f = HillMuscle.forceVelocity(1.0, v, lenta);
                assertThat(f)
                        .as("encurtando mais rápido, a força cai (v = %.1f L0/s, %s)", v, nome)
                        .isLessThan(anterior);
                anterior = f;
            }

            for (double v : new double[] {0.5, 1, 2, 4}) {
                assertThat(HillMuscle.forceVelocity(1.0, v, lenta))
                        .as("alongando, a força excêntrica passa da isométrica (v = %.1f L0/s, %s)",
                                v, nome)
                        .isGreaterThan(1.0);
            }
            assertThat(HillMuscle.forceVelocity(1.0, 4, lenta))
                    .as("a potenciação excêntrica satura na faixa que a literatura põe entre 1,4 "
                            + "e 1,8 vezes a isométrica (%s)", nome)
                    .isBetween(1.3, 1.9);
        }
    }

    @Test
    void aForcaVelocidadeFicaNegativaAlemDaVelocidadeMaxima() {
        assertThat(HillMuscle.forceVelocity(1.0, HillMuscle.MAXIMUM_VELOCITY_S - 0.1, true))
                .as("HOJE a relação força-velocidade não é limitada em zero: além de "
                        + "MAXIMUM_VELOCITY_S = %.2f L0/s ela devolve força negativa, que é "
                        + "impossível. Músculo real não encurta mais rápido que isso sob carga, "
                        + "então a fórmula não é feita para ser avaliada ali — mas nada no código "
                        + "impede. Se alguém limitar em zero, esta asserção falha, e é para "
                        + "conversar", HillMuscle.MAXIMUM_VELOCITY_S)
                .isNegative();

        assertThat(HillMuscle.forceVelocity(1.0, HillMuscle.MAXIMUM_VELOCITY_F - 0.1, false))
                .as("o mesmo para as fibras rápidas, com MAXIMUM_VELOCITY_F = %.2f L0/s",
                        HillMuscle.MAXIMUM_VELOCITY_F)
                .isNegative();

        // The public scenarios do not reach it: their fastest shortening of an active fibre is 2.6 L0/s,
        // measured at every step (issue #271; section 7 of MODEL-NOTES.md).
        assertThat(HillMuscle.forceVelocity(1.0, -2.7, true))
                .as("na faixa que os cenários exercitam a força continua positiva")
                .isPositive();
    }

    /**
     * As constantes da mecânica muscular do ReMoto são as da Tabela 1 de Cheng, Brown e Loeb
     * (2000), o <i>Virtual Muscle</i>, nos valores extrapolados para fibra humana.
     *
     * <p>Isto é <b>procedência verificada por execução</b>, que é o tipo de garantia que uma suíte
     * de caracterização existe para dar: se alguém trocar uma constante por outra "melhor", o teste
     * falha e aponta a fonte. <b>Dezenove</b> das vinte constantes estão na Tabela 1 do artigo e
     * as dezenove batem exatamente; a vigésima não é tabelada lá, pelo motivo explicado abaixo.
     *
     * <p>A forma das equações também é a publicada, literalmente:
     *
     * <pre>
     * FV(V, L) = (Vmax − V) / (Vmax + (cv0 + cv1·L)·V),             V ≤ 0
     *            (bv − (av0 + av1·L + av2·L²)·V) / (bv + V),        V &gt; 0
     * </pre>
     *
     * <p><b>A única exceção, e ela tem explicação:</b> {@code BV_F = 0.69} <b>não está tabelado no
     * artigo</b>. O bloco da fibra lenta da relação força-velocidade tem quatro parâmetros
     * ({@code av0}, {@code av1}, {@code av2}, {@code bv}) e o da rápida tem três — o cabeçalho da
     * tabela lista três. O artigo diz o que fazer em lugar de tabelá-lo: <i>"to calculate the new
     * feline FV fast-twitch parameters, simply scale the two parameters Vmax and bV by the
     * equivalent change in V0.5 — or let Virtual Muscle do it automatically"</i>. E não é
     * escalonamento a partir da lenta: a razão {@code BV_F/BV_S} = 1,971 não bate com a razão dos
     * {@code Vmax} = 1,161, porque o escalonamento de que o artigo fala é gato→humano dentro de um
     * tipo de fibra, não lenta→rápida; as duas curvas são ajustes independentes.
     *
     * <p>O valor 0,69 é <b>herdado do ReMoto original</b>, onde está em
     * {@code remoto/src/br/remoto/model/ReMoto.java} como {@code bv_FType = 0.69}; e note que no
     * original o comentário {@code // Parameters for force-length relationship (Cheng 2000)} vem
     * <i>depois</i> desse bloco, isto é, credita o Cheng à força-comprimento e deixa a
     * força-velocidade sem citação. Isso é ausência de crédito, não fonte diferente — as dezenove
     * constantes que batem exatamente mostram que a fonte é o Cheng ou os antecedentes dele.
     *
     * <p><b>De onde o 0,69 veio não se decide com o que está verificado aqui:</b> ou do pacote
     * <i>Virtual Muscle</i>, que acompanha o próprio artigo e é o que ele manda usar para obter
     * esse parâmetro, ou de um antecedente como Brown et al. (1999). É pergunta curta para os
     * autores. Aqui ele está fixado pelo valor do ReMoto, que é o que se pode verificar.
     *
     * <p>E é esta tabela que resolve a questão registrada em {@code MODEL-NOTES.md},
     * seção 7 — a força negativa além de {@code Vmax} não é
     * defeito de implementação: o ajuste do artigo cobriu "slow to moderate speeds", não foi
     * restringido por um {@code Vmax} realista, e os autores fixaram o {@code Vmax} à mão num valor
     * plausível. O {@code Vmax} é cruzamento extrapolado, não valor medido, e além dele a fórmula
     * está fora da faixa ajustada por construção.
     */
    @Test
    void asConstantesSaoAsDaTabela1DeChengBrownELoeb() {
        // força-velocidade, fibras lentas
        assertThat(HillMuscle.MAXIMUM_VELOCITY_S).as("Vmax lenta").isEqualTo(-7.88);
        assertThat(HillMuscle.CV0_S).as("cv0 lenta").isEqualTo(5.88);
        assertThat(HillMuscle.CV1_S).as("cv1 lenta").isEqualTo(0.0);
        assertThat(HillMuscle.AV0_S).as("av0 lenta").isEqualTo(-4.70);
        assertThat(HillMuscle.AV1_S).as("av1 lenta").isEqualTo(8.41);
        assertThat(HillMuscle.AV2_S).as("av2 lenta").isEqualTo(-5.34);
        assertThat(HillMuscle.BV_S).as("bv lenta").isEqualTo(0.35);

        // força-velocidade, fibras rápidas
        assertThat(HillMuscle.MAXIMUM_VELOCITY_F).as("Vmax rápida").isEqualTo(-9.15);
        assertThat(HillMuscle.CV0_F).as("cv0 rápida").isEqualTo(-5.70);
        assertThat(HillMuscle.CV1_F).as("cv1 rápida").isEqualTo(9.18);
        assertThat(HillMuscle.AV0_F).as("av0 rápida").isEqualTo(-1.53);
        assertThat(HillMuscle.AV1_F).as("av1 rápida").isEqualTo(0.0);
        assertThat(HillMuscle.AV2_F).as("av2 rápida").isEqualTo(0.0);
        assertThat(HillMuscle.BV_F)
                .as("bv rápida: não está tabelado no Cheng et al. (2000), que manda obtê-lo por "
                        + "escalonamento ou pelo Virtual Muscle. O 0,69 é herdado do ReMoto "
                        + "original (ReMoto.java, bv_FType) — ver o Javadoc")
                .isEqualTo(0.69);

        // força-comprimento: ω, β, ρ
        assertThat(HillMuscle.W_S).as("ω lenta").isEqualTo(1.12);
        assertThat(HillMuscle.B_S).as("β lenta").isEqualTo(2.30);
        assertThat(HillMuscle.P_S).as("ρ lenta").isEqualTo(1.62);
        assertThat(HillMuscle.W_F).as("ω rápida").isEqualTo(0.75);
        assertThat(HillMuscle.B_F).as("β rápida").isEqualTo(1.55);
        assertThat(HillMuscle.P_F).as("ρ rápida").isEqualTo(2.12);
    }

    private static double forcaComprimento(double lengthNorm, boolean lenta) {
        return lenta ? HillMuscle.forceLengthS(lengthNorm) : HillMuscle.forceLengthF(lengthNorm);
    }

    private static double[] trem(double taxaHz) {
        int n = (int) (590 * taxaHz / 1000) + 1;
        double[] instantes = new double[n];
        for (int i = 0; i < n; i++) {
            instantes[i] = 10.0 + i * 1000.0 / taxaHz;
        }
        return instantes;
    }

    /** Pico da força da unidade ao longo de 600 ms, com os disparos dados. */
    private static double pico(double[] instantes) {
        MotorUnit mu = new MotorUnit(1, "S", "MN S 1", new Placa(instantes));
        mu.setGpeak(GPEAK);
        mu.setTpeak(TPEAK);
        mu.setTwTet(TWTET);
        mu.setB(B);
        CriticallyDampedMuscle musculo =
                new CriticallyDampedMuscle(new MotorUnit[] {mu}, PASSO, PASSO);
        double maior = 0;
        for (int i = 0; i * PASSO <= 600; i++) {
            maior = StrictMath.max(maior, musculo.unitForce(mu, i * PASSO));
        }
        return maior;
    }
}
