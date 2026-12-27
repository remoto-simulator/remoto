package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Resposta do fuso muscular a um estiramento imposto: a pausa da Ia no encurtamento, a saída do
 * fuso dentro da faixa fisiológica e o índice dinâmico.
 *
 * <p>Sétimo invariante fisiológico da Fase 3. O cenário `legacy-stretch-reflex` impõe um trapézio
 * no ângulo: parte de 0°, sobe a 5° de dorsiflexão em 100 ms a partir de 700 ms, fica 100 ms no
 * platô e volta em 100 ms. Dorsiflexão alonga os flexores plantares, então para o sóleo a subida é
 * estiramento e a descida é encurtamento. O fusimotor do cenário é zero.
 *
 * <p><b>O que se mede no motor {@code hill1}</b> (saída do modelo de fuso, {@code fuso-ia-SOL},
 * média na janela; disparos dos aferentes Ia, por fibra):
 *
 * <table>
 * <tr><th></th><th>saída do fuso</th><th>aferentes</th></tr>
 * <tr><td>subida (estiramento)</td><td>23,3 Hz</td><td>6,32 Hz</td></tr>
 * <tr><td>platô</td><td>20,3 Hz</td><td>6,60 Hz</td></tr>
 * <tr><td>descida (encurtamento)</td><td>2,9 Hz</td><td>0,85 Hz</td></tr>
 * </table>
 *
 * <p>A Ia <b>pausa</b> no encurtamento, como na fisiologia, e a saída do fuso não passa de 29 Hz
 * depois que o modelo acomoda (nos primeiros ~300 ms há um transiente de ajuste inicial de até
 * ~630 Hz, que vem do estado inicial fora de equilíbrio e não da integração).
 *
 * <p><b>O que este teste afirmava antes, e por quê.</b> Até o motor {@code nrv1} o teste fixava o
 * contrário: a Ia <i>não</i> pausava — 69,38 Hz por fibra no encurtamento, mais que o triplo do
 * platô —, e a saída do fuso chegava a 1103 Hz. A causa era o músculo de Hill, integrado por Euler
 * explícito: neste cenário a ativação do sóleo já estava em 0,60 antes do estiramento, acima do
 * limiar de estabilidade (~0,43 com o passo de 0,05 ms), e o músculo oscilava com período de dois
 * passos, com a aceleração que o fuso recebe alternando ±786 m/s². O fuso respondia a essa
 * aceleração pelo termo M·L̈ da fibra intrafusal, e a malha reflexa fechava o círculo: as rajadas
 * de Ia excitavam os motoneurônios e mantinham a ativação acima do limiar. Com o músculo estável,
 * a ativação antes do estiramento é 0,27 e o resto segue.
 *
 * <p><b>O que fica para os autores.</b> O índice dinâmico aparece na saída do fuso (23,3 contra
 * 20,3 Hz, 1,15 vez), mas não nos disparos dos aferentes (6,32 contra 6,60 Hz). Com fusimotor zero
 * a resposta dinâmica do modelo de Mileusnic é pequena; se ela deveria ser maior numa rampa de
 * 100 ms, ou se o aferente deveria segui-la, é pergunta, não defeito estabelecido. A oscilação
 * residual de até ~48 m/s² que aparecia no platô deste cenário, quando a fibra estirava a
 * ~0,1 L0/s, vinha da troca de ramo da relação força-velocidade nesse ponto (o ReMoto_AIDP em
 * Fortran faz o mesmo); desde o motor {@code hfv1} a troca é em 0, como nas fontes (issue #240).
 */
class SpindleResponseTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "legacy-stretch-reflex.json");

    private static final double SUBIDA_DE = 700;
    private static final double SUBIDA_ATE = 800;
    private static final double PLATO_DE = 800;
    private static final double PLATO_ATE = 900;
    private static final double DESCIDA_DE = 900;
    private static final double DESCIDA_ATE = 1000;

    private static List<Double> disparos;
    private static int fibras;
    private static List<double[]> fusoIa;

    @BeforeAll
    static void rodaOEstiramento() throws Exception {
        Scenario cenario = new JsonCodec()
                .fromBytes(Files.readAllBytes(CENARIO), Scenario.class)
                .withDuration(1100);
        Recorder r = new Recorder();
        new LegacyEngine(1).run(cenario, r);

        String csv = r.outputs.get("disparos-SOL-Ia");
        assertThat(csv).as("a série de disparos dos aferentes Ia do sóleo").isNotNull();
        List<String[]> linhas = csv.lines().skip(1).map(l -> l.split(",")).toList();
        disparos = linhas.stream().map(c -> Double.parseDouble(c[0].trim())).sorted().toList();
        fibras = (int) linhas.stream().map(c -> c[1].trim()).distinct().count();

        String fuso = r.outputs.get("fuso-ia-SOL");
        assertThat(fuso).as("a saída do modelo de fuso").isNotNull();
        fusoIa = new ArrayList<>();
        fuso.lines().skip(1).forEach(l -> {
            String[] c = l.split(",");
            fusoIa.add(new double[] {Double.parseDouble(c[0].trim()), Double.parseDouble(c[1].trim())});
        });
    }

    @Test
    void aIaPausaNoEncurtamento() {
        assertThat(fibras).as("fibras Ia do sóleo").isGreaterThan(100);

        double plato = taxa(PLATO_DE, PLATO_ATE);
        double descida = taxa(DESCIDA_DE, DESCIDA_ATE);
        assertThat(descida)
                .as("aferentes: %.2f Hz por fibra no encurtamento contra %.2f Hz no platô (no motor "
                        + "hill1, 0,85 e 6,60). Até nrv1 a taxa SUBIA no encurtamento, por causa da "
                        + "oscilação numérica do músculo de Hill", descida, plato)
                .isLessThan(0.3 * plato);

        double fusoPlato = fuso(PLATO_DE, PLATO_ATE);
        double fusoDescida = fuso(DESCIDA_DE, DESCIDA_ATE);
        assertThat(fusoDescida)
                .as("saída do fuso: %.2f Hz no encurtamento contra %.2f Hz no platô (no motor hill1, "
                        + "2,9 e 20,3)", fusoDescida, fusoPlato)
                .isLessThan(0.3 * fusoPlato);
    }

    @Test
    void aSaidaDoFusoFicaNaFaixaFisiologica() {
        double maior = fusoIa.stream().filter(p -> p[0] >= ACOMODADO_DE).mapToDouble(p -> p[1]).max()
                .orElseThrow();
        assertThat(maior)
                .as("a maior saída do fuso a partir de %.0f ms: %.1f Hz (no motor hill1, 28,6). Uma "
                        + "aferência Ia satura perto de 200 Hz; até nrv1 a saída chegava a 1103 Hz no "
                        + "encurtamento, com o músculo oscilando", ACOMODADO_DE, maior)
                .isLessThan(200);
    }

    /**
     * A partir daqui o modelo já acomodou. Nos primeiros ~300 ms a saída do fuso passa de 600 Hz
     * (627,6 Hz aos 30 ms no motor hill1; 574 Hz entre 5 e 10 ms no nrv1, com ativação zero): o
     * músculo parte de um comprimento fixo, fora do equilíbrio com o tendão, e o fuso responde ao
     * ajuste. Isso não é a oscilação numérica, e é por isso que a faixa fisiológica é cobrada só
     * depois.
     */
    private static final double ACOMODADO_DE = 500;

    @Test
    void aSaidaDoFusoEMaiorNoEstiramentoQueNoPlato() {
        double subida = fuso(SUBIDA_DE, SUBIDA_ATE);
        double plato = fuso(PLATO_DE, PLATO_ATE);
        assertThat(subida)
                .as("índice dinâmico na saída do fuso: %.2f Hz no estiramento contra %.2f Hz no "
                        + "platô (no motor hill1, 23,3 e 20,3). Nos disparos dos aferentes a "
                        + "diferença não aparece — ver o javadoc", subida, plato)
                .isGreaterThan(plato);
    }

    /** Taxa média por fibra, em Hz, na janela dada. */
    private static double taxa(double de, double ate) {
        long n = disparos.stream().filter(t -> t >= de && t < ate).count();
        return n / (double) fibras / ((ate - de) / 1000.0);
    }

    /** Média da saída do modelo de fuso, em Hz, na janela dada. */
    private static double fuso(double de, double ate) {
        return fusoIa.stream().filter(p -> p[0] >= de && p[0] < ate).mapToDouble(p -> p[1]).average()
                .orElseThrow();
    }
}
