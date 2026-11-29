package br.remoto.core.model.receptor;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A Figura 4 de Mileusnic et al. (2006), reproduzida sobre o fuso do ReMoto em <b>malha aberta</b>.
 *
 * <p>Este é o experimento que separa duas coisas que a seção 6 de
 * {@code NOTAS-DO-MODELO.md} distingue: <i>o modelo do fuso está errado</i>
 * e <i>o fuso está sendo levado para fora da faixa em que foi validado</i>. A resposta, medida
 * aqui, é a segunda.
 *
 * <p><b>O protocolo é o do artigo:</b> estiramento triangular <b>imposto</b> de 0,90 a 1,08 L0 a
 * ±0,18 L0/s, em fuso <b>isolado</b>, sem realimentação aferente nenhuma — nada de malha reflexa,
 * nada de músculo, nada de motoneurônio. Três condições: sem acionamento fusimotor; só dinâmico, a
 * 35, 70 e 200 pps; só estático, nos mesmos valores. Ganhos os do ReMoto
 * ({@code ConfigurationAssembler}): 7000 / 3800 / 3000.
 *
 * <p><b>O que o artigo prevê</b>, verbatim: o aferente primário <i>"was silenced when influenced by
 * dynamic fusimotor stimulation or was maintained when under static fusimotor stimulation"</i>, e o
 * mecanismo é nomeado — <i>"activity during the shortening phase requires static drive because the
 * viscosity of the bag1 fiber causes its transduction zone to be slack"</i>. O pico validado em
 * todos os protocolos foi <i>"around 100 pps"</i>.
 *
 * <p><b>O que foi medido</b> (pps, a fase de encurtamento ignorando os 50 ms do canto do
 * triângulo):
 *
 * <table border="1">
 *   <caption>Taxa da Ia no estiramento triangular imposto</caption>
 *   <tr><th>condição</th><th>platô</th><th>pico alongando</th><th>média encurtando</th>
 *       <th>mínimo encurtando</th></tr>
 *   <tr><td>sem fusimotor</td>      <td>0,00</td><td>27,76</td><td>0,86</td><td>0,00</td></tr>
 *   <tr><td>só dinâmico 35</td>     <td>0,00</td><td>47,25</td><td>0,54</td><td>0,00</td></tr>
 *   <tr><td>só dinâmico 70</td>     <td>1,81</td><td>71,76</td><td>0,21</td><td>0,00</td></tr>
 *   <tr><td>só dinâmico 200</td>    <td>6,49</td><td>97,36</td><td>0,38</td><td>0,00</td></tr>
 *   <tr><td>só estático 35</td>     <td>1,40</td><td>28,44</td><td>4,09</td><td>0,00</td></tr>
 *   <tr><td>só estático 70</td>     <td>8,10</td><td>30,11</td><td>12,08</td><td>7,78</td></tr>
 *   <tr><td>só estático 200</td>    <td>15,27</td><td>35,96</td><td>20,53</td><td>16,11</td></tr>
 * </table>
 *
 * <p><b>O fuso do ReMoto reproduz a figura, qualitativa e quantitativamente.</b> Sem acionamento
 * estático a atividade no encurtamento é praticamente nula nas quatro condições (0,21 a 0,86 pps de
 * média, com mínimo exatamente zero); com estático a 70 e a 200 pps ela se mantém e <b>nunca chega
 * a zero</b>; e o pico alongando cresce com o acionamento dinâmico até 97,4 pps, que é o "around
 * 100 pps" do artigo.
 *
 * <p><b>A consequência, que a seção 6 do {@code NOTAS-DO-MODELO.md} registra.</b> O cenário {@code estiramento-tornozelo} roda com
 * acionamento fusimotor dinâmico e estático em <b>zero</b> (os campos não têm inicializador no
 * {@code Configuration}), isto é, na primeira linha da tabela — onde o modelo prevê silêncio e
 * entrega silêncio. Mas naquele cenário a Ia dá <b>69,38 Hz</b> na fase de encurtamento, e a saída
 * do fuso chega a <b>1103 Hz</b>. Como o modelo isolado está correto, <b>a diferença vem da malha
 * fechada</b>: dentro da fase nominal de encurtamento a velocidade do músculo não é monotônica (vai
 * de −0,959 a +0,628 L0/s, medido), porque o reflexo faz o músculo oscilar. O fuso responde a
 * alongamento real, repetidamente, dentro de uma janela rotulada de encurtamento.
 *
 * <p>Somem-se três fatos da formulação, nenhum deles erro de código: o termo de velocidade
 * {@code |v|^0,3} tem <b>derivada infinita em zero</b>, a malha faz a velocidade <b>cruzar zero</b>
 * muitas vezes, e a equação 7 é linear no estiramento sensorial e <b>sem teto</b>. Toda a validação
 * do artigo foi com cinemática imposta e suave, em fuso isolado — exatamente o que este teste faz,
 * e não o que um cenário de malha fechada faz.
 *
 * <p><b>Então a recomendação muda de natureza:</b> não é corrigir o fuso, é reconhecer que ele está
 * sendo avaliado fora da faixa validada, e decidir se vale limitar a saída a um teto fisiológico ou
 * suavizar o termo de velocidade perto de zero. Decisão dos autores; mas agora com o experimento
 * feito, e não com uma suspeita.
 */
class SpindleShorteningPauseTest {

    private static final double PASSO = 0.05;
    private static final double L_MIN = 0.90;
    private static final double L_MAX = 1.08;
    /** 0,18 L0/s, em L0 por milissegundo — a unidade que {@code step} espera. */
    private static final double V = 0.18 / 1000.0;
    private static final double REPOUSO_MS = 500;
    private static final double SUBIDA_MS = (L_MAX - L_MIN) / V;
    private static final double TOTAL_MS = REPOUSO_MS + 2 * SUBIDA_MS;

    /** Taxa da Ia no triangular imposto: pico alongando, e média e mínimo encurtando. */
    private record Resposta(double picoAlongando, double mediaEncurtando, double minEncurtando) { }

    private static Resposta triangular(double gammaDinamico, double gammaEstatico) {
        MileusnicSpindle fuso = new MileusnicSpindle(
                "SOL", PASSO, gammaDinamico, gammaEstatico, 7000, 3800, 3000);

        double pico = 0;
        double soma = 0;
        double minimo = Double.MAX_VALUE;
        int n = 0;

        for (int i = 0; i < Math.round(TOTAL_MS / PASSO); i++) {
            double t = i * PASSO;
            double comprimento;
            double velocidade;
            if (t < REPOUSO_MS) {
                comprimento = L_MIN;
                velocidade = 0;
            } else if (t < REPOUSO_MS + SUBIDA_MS) {
                velocidade = V;
                comprimento = L_MIN + (t - REPOUSO_MS) * V;
            } else {
                velocidade = -V;
                comprimento = L_MAX - (t - REPOUSO_MS - SUBIDA_MS) * V;
            }

            fuso.step(t, comprimento, velocidade, 0);
            double ia = fuso.iaFiringRate();

            if (t >= REPOUSO_MS && t < REPOUSO_MS + SUBIDA_MS) {
                pico = Math.max(pico, ia);
            }
            // o canto do triângulo tem transiente; o artigo olha a fase, não o canto
            if (t >= REPOUSO_MS + SUBIDA_MS + 50) {
                soma += ia;
                minimo = Math.min(minimo, ia);
                n++;
            }
        }
        return new Resposta(pico, soma / n, minimo);
    }

    @Test
    void semAcionamentoEstaticoAIaSilenciaNoEncurtamento() {
        double[][] semEstatico = {{0, 0}, {35, 0}, {70, 0}, {200, 0}};
        for (double[] cond : semEstatico) {
            Resposta r = triangular(cond[0], cond[1]);
            assertThat(r.mediaEncurtando())
                    .as("com dinâmico %.0f pps e estático 0, o modelo publicado prevê silêncio no "
                            + "encurtamento, porque a viscosidade da fibra bag1 deixa a zona de "
                            + "transdução frouxa. Medido: média de %.2f pps", cond[0],
                            r.mediaEncurtando())
                    .isLessThan(1.5);
            assertThat(r.minEncurtando())
                    .as("e a taxa chega a zero em algum ponto do encurtamento (dinâmico %.0f pps)",
                            cond[0])
                    .isZero();
        }
    }

    @Test
    void comAcionamentoEstaticoAIaMantemAtividadeNoEncurtamento() {
        for (double estatico : new double[] {70, 200}) {
            Resposta r = triangular(0, estatico);
            assertThat(r.mediaEncurtando())
                    .as("com estático %.0f pps a atividade é MANTIDA no encurtamento, que é a outra "
                            + "metade do critério do artigo. Medido: média de %.2f pps",
                            estatico, r.mediaEncurtando())
                    .isGreaterThan(8);
            assertThat(r.minEncurtando())
                    .as("e nunca silencia: o mínimo no encurtamento com estático %.0f pps foi "
                            + "%.2f pps", estatico, r.minEncurtando())
                    .isGreaterThan(5);
        }

        // 35 pps é a borda: a média se mantém, mas a taxa ainda toca zero
        Resposta borda = triangular(0, 35);
        assertThat(borda.mediaEncurtando())
                .as("com estático 35 pps a atividade já é cinco vezes a do caso sem fusimotor, mas "
                        + "ainda toca zero — é a borda do efeito")
                .isGreaterThan(3);
    }

    @Test
    void oPicoNoAlongamentoFicaNaFaixaValidadaPeloArtigo() {
        assertThat(triangular(200, 0).picoAlongando())
                .as("o artigo valida pico 'around 100 pps' em todos os protocolos; com dinâmico a "
                        + "200 pps o fuso do ReMoto dá o pico mais alto do conjunto")
                .isBetween(80.0, 120.0);

        double anterior = 0;
        for (double dinamico : new double[] {0, 35, 70, 200}) {
            double pico = triangular(dinamico, 0).picoAlongando();
            assertThat(pico)
                    .as("o pico no alongamento cresce com o acionamento dinâmico (%.0f pps deu "
                            + "%.2f)", dinamico, pico)
                    .isGreaterThan(anterior);
            anterior = pico;
        }

        assertThat(anterior)
                .as("e todo o conjunto fica longe dos 1103 Hz que o cenário de malha fechada "
                        + "produz: com cinemática imposta e suave, o fuso não passa de ~100 pps. "
                        + "É a malha, não o modelo")
                .isLessThan(150);
    }
}
