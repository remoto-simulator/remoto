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
 * Resposta do fuso muscular a um estiramento imposto: índice dinâmico, e a <b>ausência</b> da
 * pausa da Ia no encurtamento.
 *
 * <p>Sétimo invariante fisiológico da Fase 3. Dos três que o plano pede — índice dinâmico,
 * sensibilidade à velocidade e pausa da Ia —, o primeiro se sustenta e o terceiro <b>não</b>.
 *
 * <p>O cenário `estiramento-tornozelo` impõe um trapézio no ângulo: parte de 0°, sobe a 5° de
 * dorsiflexão em 100 ms a partir de 700 ms, fica 100 ms no platô e volta em 100 ms. Dorsiflexão
 * alonga os flexores plantares, então para o sóleo a subida é estiramento e a descida é
 * encurtamento. Verificado na velocidade que o fuso de fato recebe
 * ({@code (lengthNorm - lastNormLength) / passo}): <b>+0,386 L0/s</b> em média na subida e
 * <b>−0,323 L0/s</b> na descida — sinal correto nas duas fases.
 *
 * <p><b>O que se sustenta: o índice dinâmico.</b> A taxa dos aferentes Ia do sóleo é de 30,75 Hz
 * por fibra durante a subida e 19,95 Hz no platô. A resposta ao movimento é maior que a resposta
 * ao comprimento mantido, que é a definição do índice dinâmico.
 *
 * <p><b>O que não se sustenta: a pausa da Ia.</b> No encurtamento a taxa <b>sobe</b> para
 * 69,38 Hz — mais que o triplo do platô — em vez de pausar. E a saída do modelo de fuso
 * ({@code fuso-ia-SOL}) chega a <b>1103 Hz</b> na janela de 920 a 940 ms, valor impossível para
 * uma aferência Ia, que na literatura satura perto de 200 Hz. O aferente corta isso pelo
 * refratário de 5 ms, e é só por isso que a taxa observada não é absurda também.
 *
 * <p><b>Uma parte da explicação, medida:</b> dentro da fase de encurtamento a velocidade não é
 * monotônica — ela vai de −0,959 a +0,628 L0/s, porque a malha reflexa faz o músculo oscilar.
 * O termo de velocidade do modelo de Mileusnic é {@code signum(v)·|v|^a} com {@code a} fracionário,
 * que é muito íngreme perto de zero: pequenas oscilações viram transientes grandes na saída. Não
 * investiguei além disto, e **não** afirmo que seja a causa completa.
 *
 * <p><b>Pergunta para os autores:</b> a saída do fuso deveria ser limitada a uma faixa
 * fisiológica? E a ausência da pausa no encurtamento é consequência aceita da formulação, ou
 * defeito? Ver {@code campanha/ACHADOS-PARA-OS-AUTORES.md}.
 *
 * <p>Este teste fixa o comportamento de <b>hoje</b>, inclusive o que está errado. Se alguém
 * corrigir a pausa, a segunda asserção falha — e é aí que se quer uma conversa.
 */
class SpindleResponseTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "estiramento-tornozelo.json");

    private static final double SUBIDA_DE = 700;
    private static final double SUBIDA_ATE = 800;
    private static final double PLATO_DE = 800;
    private static final double PLATO_ATE = 900;
    private static final double DESCIDA_DE = 900;
    private static final double DESCIDA_ATE = 1000;

    private static List<Double> disparos;
    private static int fibras;
    private static List<Double> fusoIa;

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
            double t = Double.parseDouble(c[0].trim());
            if (t >= DESCIDA_DE && t < DESCIDA_ATE) {
                fusoIa.add(Double.parseDouble(c[1].trim()));
            }
        });
    }

    @Test
    void aRespostaDinamicaEMaiorQueAEstatica() {
        assertThat(fibras).as("fibras Ia do sóleo").isGreaterThan(100);

        double subida = taxa(SUBIDA_DE, SUBIDA_ATE);
        double plato = taxa(PLATO_DE, PLATO_ATE);

        assertThat(subida)
                .as("índice dinâmico: a taxa durante o estiramento (%.2f Hz) tem de ser maior que "
                        + "a do comprimento mantido (%.2f Hz)", subida, plato)
                .isGreaterThan(plato * 1.3);
    }

    @Test
    void aPausaDaIaNoEncurtamentoNaoAcontece() {
        double plato = taxa(PLATO_DE, PLATO_ATE);
        double descida = taxa(DESCIDA_DE, DESCIDA_ATE);

        assertThat(descida)
                .as("HOJE a Ia NÃO pausa no encurtamento: a taxa sobe de %.2f Hz no platô para "
                        + "%.2f Hz na descida. O esperado fisiologicamente é o contrário — a Ia "
                        + "silencia quando o músculo encurta. Se esta asserção falhar porque a "
                        + "taxa caiu, alguém corrigiu a pausa, e isso muda todo cenário com "
                        + "estiramento: é para conversar, não para atualizar o teste", plato,
                        descida)
                .isGreaterThan(plato);

        double maiorSaida = fusoIa.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
        assertThat(maiorSaida)
                .as("HOJE a saída do modelo de fuso passa de 1000 Hz no encurtamento (medido: "
                        + "%.1f Hz), o que é impossível para uma aferência Ia — na literatura ela "
                        + "satura perto de 200 Hz. O aferente corta isso pelo refratário de 5 ms. "
                        + "Se alguém limitar a saída a uma faixa fisiológica, esta asserção falha",
                        maiorSaida)
                .isGreaterThan(500);
    }

    /** Taxa média por fibra, em Hz, na janela dada. */
    private static double taxa(double de, double ate) {
        long n = disparos.stream().filter(t -> t >= de && t < ate).count();
        return n / (double) fibras / ((ate - de) / 1000.0);
    }
}
