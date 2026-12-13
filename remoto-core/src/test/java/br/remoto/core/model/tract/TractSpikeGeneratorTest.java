package br.remoto.core.model.tract;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.signal.Modulation.Shape;
import br.remoto.core.model.tract.TractSpikeGenerator.Distribution;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Taxas dos processos de disparo dos tratos e a modulação da média pelo sinal. */
class TractSpikeGeneratorTest {

    private static final double STEP = 0.05;
    private static final Modulation NO_SIGNAL = new Modulation(Shape.NONE, 0, 0, 0, 0, 0, 0, 0, 0);

    private final List<Double> fired = new ArrayList<>();
    private final List<Double> recorded = new ArrayList<>();

    private final TractSpikeGenerator.Output output = new TractSpikeGenerator.Output() {
        public void fire(double t) {
            fired.add(t);
        }

        public void record(double t) {
            recorded.add(t);
        }

        public void unrecordFirst() {
            recorded.remove(0);
        }
    };

    @BeforeEach
    void seed() {
        Rng.seed(42);
    }

    @AfterEach
    void unseed() {
        Rng.reset();
    }

    private void run(TractSpikeGenerator generator, double tfin) {
        generator.reset();
        int steps = (int) Math.round(tfin / STEP);
        for (int i = 0; i < steps; i++) {
            generator.step(i * STEP);
        }
    }

    @Test
    void poissonDisparaNaTaxaMedia() {
        // 10 ms de intervalo médio: 100 Hz, 1000 disparos em 10 s
        run(new TractSpikeGenerator(Distribution.POISSON, 10, 0, NO_SIGNAL, false, STEP, output), 10_000);
        assertThat(fired.size()).isBetween(880, 1120);
        // o reset anota um disparo em 0 que não chega às sinapses
        assertThat(recorded).hasSize(fired.size() + 1);
        assertThat(recorded.get(0)).isZero();
    }

    @Test
    void gamaIntegraATaxaAteOLimiar() {
        // ordem 4: intervalos com média 20 ms e coeficiente de variação 1/2
        run(new TractSpikeGenerator(Distribution.GAMMA, 20, 4, NO_SIGNAL, false, STEP, output), 20_000);
        assertThat(fired.size()).isBetween(920, 1080);
        double cv = coefficientOfVariation(fired);
        assertThat(cv).isCloseTo(0.5, within(0.06));
    }

    @Test
    void gaussianaAnotaOProximoDisparoSorteado() {
        run(new TractSpikeGenerator(Distribution.GAUSSIAN, 10, 1, NO_SIGNAL, false, STEP, output), 1_000);
        // cada disparo chega às sinapses no primeiro passo depois do tempo sorteado
        assertThat(fired.size()).isBetween(95, 101);
        for (int i = 0; i < fired.size(); i++) {
            assertThat(fired.get(i) - recorded.get(i)).isBetween(0.0, STEP + 1e-9);
        }
        // o trem tem também o próximo disparo, ainda por vir
        assertThat(recorded).hasSize(fired.size() + 1);
    }

    @Test
    void semMediaSoDisparaNaJanelaDoSinal() {
        // sinal constante de 5 ms entre 1 e 2 s, somado ao intervalo
        Modulation isi = new Modulation(Shape.CONSTANT, 1000, 2000, 5, 0, 0, 0, 0, 0);
        run(new TractSpikeGenerator(Distribution.POISSON, 0, 0, isi, false, STEP, output), 3_000);
        assertThat(fired).allSatisfy(t -> assertThat(t).isBetween(1000.0, 2000.001));
        assertThat(fired.size()).isBetween(160, 240);
    }

    @Test
    void sinalDeTaxaSomaHertz() {
        Modulation rate = new Modulation(Shape.CONSTANT, 1000, 2000, 50, 0, 0, 0, 0, 0);
        TractSpikeGenerator tract = new TractSpikeGenerator(Distribution.POISSON, 0, 0, rate, true, STEP, output);
        assertThat(tract.meanValue(1500)).isEqualTo(20); // 50 Hz
        assertThat(tract.meanValue(500)).isEqualTo(2000); // sem taxa: o limite superior

        TractSpikeGenerator withMean = new TractSpikeGenerator(Distribution.POISSON, 20, 0, rate, true, STEP, output);
        assertThat(withMean.meanValue(1500)).isEqualTo(10); // 50 Hz + 50 Hz
        assertThat(withMean.meanValue(500)).isEqualTo(20);
    }

    @Test
    void aMediaNaoPassaDe2kHz() {
        Modulation isi = new Modulation(Shape.CONSTANT, 0, 1000, -50, 0, 0, 0, 0, 0);
        TractSpikeGenerator tract = new TractSpikeGenerator(Distribution.POISSON, 10, 0, isi, false, STEP, output);
        assertThat(tract.meanValue(500)).isEqualTo(0.5);
    }

    /**
     * A rate that goes negative gets the interval of a rate of zero, 2000 ms, and not the 2 kHz
     * ceiling.
     *
     * <p>With the signal on the rate, the rate of the tract is {@code 1000 / MEAN} (Hz, the plateau)
     * plus the signal, and the interval is its reciprocal, held between 0.5 and 2000 ms. Until engine
     * {@code rate1} the reciprocal was taken below {@code −step} as well, as in the original
     * ({@code NeuralTract.meanValue}): a negative interval, which the 0.5 ms floor turned into 2 kHz.
     * Measured before the correction, one fibre, a plateau of 20 Hz and a sine of 20 Hz for 1 s at
     * 0.05 ms: 681 spikes with an amplitude of 40 Hz, which takes the sum below zero for a third of
     * each cycle, and 25 with an amplitude of 10 Hz, which never does. A rate within one step of zero
     * got 2000 ms in the original already; a negative one now gets the same, so the correction makes
     * no new choice. Whether a rate of zero should silence the tract, rather than leave each fibre at
     * 0.5 Hz, is a question for the authors. No public scenario reaches a negative rate: their sines
     * stay above 36 Hz.
     *
     * <p>With a 40 Hz sine on a 20 Hz plateau, the positive part of the rate averages
     * {@code (80π/3 + 40√3) / 2π} = 24.4 Hz, and the negative third adds 0.5 Hz × 1/3.
     */
    @Test
    void aNegativeRateGetsTheIntervalOfARateOfZero() {
        Modulation down = new Modulation(Shape.CONSTANT, 0, 1000, -50, 0, 0, 0, 0, 0);
        assertThat(new TractSpikeGenerator(Distribution.POISSON, 50, 0, down, true, STEP, output).meanValue(500))
                .as("a plateau of 20 Hz and a signal of −50 Hz: a rate of −30 Hz, the interval of a rate of zero."
                        + " Before rate1, 1000 / −30 = −33 ms, raised to the 0.5 ms floor")
                .isEqualTo(2000);
        assertThat(new TractSpikeGenerator(Distribution.POISSON, 0, 0, down, true, STEP, output).meanValue(500))
                .as("without a plateau, a signal of −50 Hz alone")
                .isEqualTo(2000);

        Modulation sine = new Modulation(Shape.SINE, 0, 1000, 40, 20, 0, 0, 0, 0);
        run(new TractSpikeGenerator(Distribution.POISSON, 50, 0, sine, true, STEP, output), 1_000);
        assertThat(fired.size())
                .as("a sine of 40 Hz on a plateau of 20 Hz, 1 s: about 24.5 spikes expected; 681 before rate1")
                .isBetween(10, 45);
    }

    /**
     * <b>Defeito do modelo original, caracterizado:</b> um trato gama com ordem 0 não dispara
     * nunca, e o ReMoto 4 reproduz isso fielmente.
     *
     * <p>O limiar do processo gama é {@code Draws.gamma(1/ordem, ordem)}, que multiplica
     * {@code ordem} sorteios uniformes e devolve {@code -(1/ordem)·log(produto)}. Com
     * <b>ordem 0</b> o laço não roda, o produto fica 1, o logaritmo dá 0, e o resultado é
     * {@code -Infinity · 0 = NaN}. Como {@code yInt >= NaN} é sempre falso, o trato anota o disparo
     * inicial do {@code reset()} e fica mudo pelo resto da simulação. (Com ordem entre 0 e 1 o
     * limiar saía exatamente 0 e o trato disparava a cada passo; desde o motor {@code gam1} a ordem
     * fracionária é um processo gama de verdade, ver
     * {@link #aFractionalOrderFiresAtTheDeclaredRateWithItsOwnVariation}.)
     *
     * <p><b>Isto não é borda teórica: é o estado do banco original.</b> As 18 linhas de
     * {@code NEURON_TYPE} com distribuição {@code 'Gm'} do banco têm todas {@code STD = 0} e estão
     * todas ativas, porque o DAO original nunca gravou a ordem do processo (ver {@code MODEL-NOTES.md},
     * seção 4). O código original faz exatamente a mesma conta,
     * em {@code remoto/src/br/remoto/model/Neuron/NeuralTract.java} linha 73, com
     * {@code Distribution.gammaPoint} idêntico a {@code Draws.gamma}. Ou seja: <b>no ReMoto
     * original, selecionar comando descendente gama resultava em nenhum comando descendente.</b>
     *
     * <p>Medido num cenário: {@code projectfr-descending-command} com a ordem removida deu
     * <b>400 disparos</b> no trato — exatamente um por fibra, o do reset — e <b>0 disparos</b> no
     * sóleo, contra 358 com a ordem 10. A simulação completou os 2000 ms e reportou sucesso.
     *
     * <p>Os 45 cenários públicos escapam porque as conversões do {@code projectFR} e do
     * {@code ReMoto_AIDP} trouxeram a ordem explícita, que o ReMoto 4 grava em
     * {@code legacy.settings.tractStd}. Quem monta um trato gama na interface e deixa a ordem em
     * zero, não.
     *
     * <p><b>Por que não está corrigido:</b> corrigir exige escolher uma ordem, e a ordem não é
     * constante do modelo — é função do nível de força (7 em 10% da CVM a 2 em 80%, Watanabe et al.
     * 2013). Escolher por conta própria mudaria 17 referências e falsificaria o nível de força que
     * cada configuração representa. É decisão dos autores. Este teste existe para que o
     * comportamento esteja pinado e visível, e não descoberto outra vez por acidente.
     */
    @Test
    void ordemZeroNoProcessoGamaDeixaOTratoMudo() {
        TractSpikeGenerator mudo =
                new TractSpikeGenerator(Distribution.GAMMA, 20, 0, NO_SIGNAL, false, STEP, output);
        run(mudo, 1_000);

        assertThat(fired)
                .as("com ordem 0 o limiar sai NaN e a comparação yInt >= NaN é sempre falsa: o "
                        + "trato não propaga disparo nenhum em 1 segundo. Se esta asserção falhar, "
                        + "alguém corrigiu o processo gama — e aí as referências das 17 "
                        + "configurações do banco com trato gama mudam, deliberadamente")
                .isEmpty();
        assertThat(recorded)
                .as("mas o reset anota um disparo inicial no trem do terminal, que não chega às "
                        + "sinapses — é o que faz um trato de 400 fibras somar exatamente 400 "
                        + "disparos numa corrida inteira")
                .hasSize(1);
    }

    /**
     * A gamma order that is not a whole number is a gamma process of that order: the tract fires at
     * the rate its mean interval declares, with a coefficient of variation of the intervals of 1/√k.
     *
     * <p>Until engine {@code gam1} the draw of the threshold ran only the whole part of the order
     * ({@code Draws.gamma}): with order 2.5 the tract fired 1.25 times as fast as declared, with the
     * variation of order 2, and with an order between 0 and 1 the threshold was exactly 0 and it
     * fired on every step, 20 kHz at the default step. The orders of Watanabe et al. (2013) are whole
     * numbers at the force levels they tabulate, and a calibration that searches the order between
     * them needs the ones in between.
     *
     * <p>Mean interval of 20 ms over 200 s, about 10 000 intervals for each order.
     */
    @Test
    void aFractionalOrderFiresAtTheDeclaredRateWithItsOwnVariation() {
        for (double order : new double[] {0.5, 1.5, 2.5, 2.9}) {
            fired.clear();
            recorded.clear();
            run(new TractSpikeGenerator(Distribution.GAMMA, 20, order, NO_SIGNAL, false, STEP, output), 200_000);

            double meanInterval = (fired.get(fired.size() - 1) - fired.get(0)) / (fired.size() - 1);
            assertThat(meanInterval)
                    .as("order %s: the mean interval is the declared 20 ms (%d spikes). 20·⌊k⌋/k ms is the"
                            + " defect of before gam1; 0.05 ms, a spike on every step, is what an order below"
                            + " 1 gave", order, fired.size())
                    .isCloseTo(20, org.assertj.core.data.Percentage.withPercentage(4));
            assertThat(coefficientOfVariation(fired))
                    .as("order %s: the CV of the intervals is 1/√k = %.4f, not that of the whole part of the"
                            + " order", order, 1 / Math.sqrt(order))
                    .isCloseTo(1 / Math.sqrt(order), org.assertj.core.data.Percentage.withPercentage(6));
        }
    }

    /**
     * O coeficiente de variação dos intervalos de um processo gama de ordem <i>k</i> é
     * {@code 1/√k}, e é isso que o gerador do ReMoto 4 entrega.
     *
     * <p>Isto resolve por medição uma dúvida que o papel não resolveu. Cardoso de Oliveira et al.
     * (2022), §2.1.5, descrevem o gerador ao contrário do que o ReMoto faz: sorteiam um valor a
     * cada passo, acumulam, e disparam quando a soma alcança o ISI médio; o ReMoto acumula a taxa e
     * compara com um limiar sorteado. A equação (20) do artigo não sobreviveu à extração de texto
     * do PDF, então não deu para confrontar as duas formulações no papel. Mas as duas têm de
     * entregar o mesmo CV, e é o CV que define o processo.
     *
     * <p>Medido com ISI médio de 20 ms em 200 s, para as ordens que os cenários e a literatura
     * usam. A tolerância de 12% é o erro amostral esperado de um CV estimado com alguns milhares de
     * intervalos.
     */
    @Test
    void oCvDosIntervalosDaUmSobreRaizDaOrdem() {
        for (double ordem : new double[] {1, 2, 4, 5, 7, 10, 25}) {
            fired.clear();
            recorded.clear();
            run(new TractSpikeGenerator(Distribution.GAMMA, 20, ordem, NO_SIGNAL, false, STEP,
                    output), 200_000);

            double esperado = 1 / Math.sqrt(ordem);
            assertThat(coefficientOfVariation(fired))
                    .as("ordem %.0f: o CV dos intervalos tem de dar 1/√%.0f = %.4f (medido com "
                            + "%d disparos). É isto que define o processo gama, qualquer que seja "
                            + "a formulação do algoritmo", ordem, ordem, esperado, fired.size())
                    .isCloseTo(esperado, org.assertj.core.data.Percentage.withPercentage(12));
        }
    }

    private static double coefficientOfVariation(List<Double> spikes) {
        double sum = 0;
        double sumSq = 0;
        int n = spikes.size() - 1;
        for (int i = 1; i < spikes.size(); i++) {
            double isi = spikes.get(i) - spikes.get(i - 1);
            sum += isi;
            sumSq += isi * isi;
        }
        double mean = sum / n;
        return Math.sqrt(sumSq / n - mean * mean) / mean;
    }
}
