package br.remoto.core.engine.legacy;

import br.remoto.core.protocol.Protocols;
import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Inibição recíproca Ia: um pulso no nervo do antagonista inibe o reflexo H do agonista, com um
 * curso temporal próprio — nada antes, inibição quase total logo depois, recuperação em dezenas de
 * milissegundos.
 *
 * <p>Sexto invariante fisiológico da Fase 3, e o primeiro a medir uma via de <b>duas</b> sinapses:
 * aferente Ia do antagonista, interneurônio inibitório Ia, motoneurônio do agonista.
 *
 * <p><b>O curso temporal medido</b> (cenário `projectfr-reciprocal-inhibition`, pulso teste no
 * tibial posterior adiado para 50 ms, condicionante no fibular comum, varrendo o intervalo
 * condicionamento-teste de −5 a +30 ms):
 *
 * <table border="1">
 * <caption>Reflexo H do sóleo e onda M, por intervalo</caption>
 * <tr><th>CT (ms)</th><th>H (unidades)</th><th>H p2p (mV)</th><th>M (unidades)</th></tr>
 * <tr><td>−5 a −1</td><td>475</td><td>2,471</td><td>204</td></tr>
 * <tr><td>0</td><td>448</td><td>2,112</td><td>204</td></tr>
 * <tr><td><b>+1</b></td><td><b>0</b></td><td><b>0,029</b></td><td>204</td></tr>
 * <tr><td>+2</td><td>39</td><td>0,043</td><td>204</td></tr>
 * <tr><td>+3</td><td>199</td><td>0,582</td><td>204</td></tr>
 * <tr><td>+10</td><td>433</td><td>1,940</td><td>204</td></tr>
 * <tr><td>+30</td><td>464</td><td>2,392</td><td>204</td></tr>
 * </table>
 *
 * <p>Três propriedades, e a terceira é a que dá confiança nas outras duas:
 *
 * <ol>
 *   <li><b>Nada em intervalo negativo.</b> Um condicionante que chega depois do teste não pode
 *       afetá-lo, e não afeta: 475 unidades, idêntico, de −5 a −1 ms.</li>
 *   <li><b>Inibição praticamente total em +1 ms</b>, que é a latência de uma via dissináptica, com
 *       recuperação progressiva ao longo de dezenas de milissegundos — em +30 ms o reflexo voltou
 *       a 97,7% do tamanho.</li>
 *   <li><b>A onda M não se move: 204 unidades em todos os intervalos.</b> É o controle interno que
 *       separa o que é espinhal do que seria periférico. Se o condicionante estivesse alterando a
 *       excitabilidade do axônio motor ou a transmissão neuromuscular, a onda M andaria junto. Ela
 *       não anda, então a inibição acontece na medula.</li>
 * </ol>
 */
class ReciprocalInhibitionTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "projectfr-reciprocal-inhibition.json");

    /** O pulso teste adiado, para o condicionante caber em intervalos de até 30 ms. */
    private static final double TESTE_MS = 50.0;
    private static final double DURACAO_MS = 120.0;

    // As janelas vêm do próprio protocolo, e não repetidas aqui: assim o teste não pode discordar
    // do que o comando `remoto sweep --protocol ct` mede. Medi com janelas minhas primeiro e o
    // reflexo veio 102 em vez de 475 — a de H estava estreita demais.
    private static final double M_DE = Protocols.M_WINDOW[0];
    private static final double M_ATE = Protocols.M_WINDOW[1];
    private static final double H_DE = Protocols.H_WINDOW[0];
    private static final double H_ATE = Protocols.H_WINDOW[1];

    @Test
    void oCondicionanteInibeOReflexoHSemTocarNaOndaM() throws Exception {
        int baseH = reflexo(-3, true);
        int baseM = reflexo(-3, false);

        assertThat(baseH)
                .as("o reflexo H sem condicionamento efetivo tem de ser substancial, senão não há "
                        + "o que inibir")
                .isGreaterThan(200);
        assertThat(baseM)
                .as("a onda M de referência")
                .isGreaterThan(50);

        int inibidoH = reflexo(1, true);
        assertThat(inibidoH)
                .as("com o condicionante 1 ms antes do teste, a inibição recíproca dissináptica "
                        + "tem de ser quase total: medido %d contra %d sem condicionamento",
                        inibidoH, baseH)
                .isLessThan(baseH / 10);

        int recuperadoH = reflexo(30, true);
        assertThat(recuperadoH)
                .as("em 30 ms a inibição já passou quase toda: medido %d contra %d", recuperadoH,
                        baseH)
                .isGreaterThan((int) (baseH * 0.8));

        // O controle que separa espinhal de periférico.
        assertThat(reflexo(1, false))
                .as("a onda M NÃO pode mudar com o condicionamento. Se mudar, o efeito não é "
                        + "inibição espinhal: é o condicionante alterando a excitabilidade do "
                        + "axônio motor ou a transmissão neuromuscular, e aí a medida do reflexo "
                        + "não significa o que o nome diz")
                .isEqualTo(baseM);
        assertThat(reflexo(30, false))
                .as("a onda M no intervalo longo, pelo mesmo motivo")
                .isEqualTo(baseM);
    }

    /** Unidades na janela do reflexo H (ou da onda M) com o intervalo condicionamento-teste dado. */
    private static int reflexo(double intervaloMs, boolean reflexoH) throws Exception {
        Recorder r = new Recorder();
        new LegacyEngine(1).run(cenario(intervaloMs), r);

        String csv = r.outputs.get("disparos-SOL");
        assertThat(csv).as("a série de disparos do sóleo").isNotNull();
        double de = TESTE_MS + (reflexoH ? H_DE : M_DE);
        double ate = TESTE_MS + (reflexoH ? H_ATE : M_ATE);
        return (int) csv.lines().skip(1)
                .map(linha -> linha.split(","))
                .filter(campos -> {
                    double t = Double.parseDouble(campos[0].trim());
                    return t >= de && t <= ate;
                })
                .map(campos -> campos[1].trim())
                .distinct()
                .count();
    }

    /**
     * O cenário com o pulso teste em {@link #TESTE_MS} e o condicionante {@code intervaloMs} antes
     * dele; intervalo negativo põe o condicionante <b>depois</b> do teste.
     */
    private static Scenario cenario(double intervaloMs) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(CENARIO), Scenario.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> tabelas = (Map<String, Object>) base.legacy().get("tables");
        @SuppressWarnings("unchecked")
        Map<String, Object> nervos = (Map<String, Object>) tabelas.get("NERVE");
        @SuppressWarnings("unchecked")
        List<String> colunas = (List<String>) nervos.get("columns");
        @SuppressWarnings("unchecked")
        List<List<Object>> linhas = (List<List<Object>>) nervos.get("rows");

        int iNervo = colunas.indexOf("CD_NERVE");
        int iAtivo = colunas.indexOf("ACTIVE");
        int iInicio = colunas.indexOf("START");
        int iFim = colunas.indexOf("STOP");
        int iFreq = colunas.indexOf("FREQUENCY");

        boolean teste = false;
        boolean condicionante = false;
        for (List<Object> linha : linhas) {
            String nervo = String.valueOf(linha.get(iNervo));
            if ("PTN".equals(nervo)) {
                linha.set(iAtivo, 1);
                linha.set(iInicio, TESTE_MS);
                linha.set(iFim, TESTE_MS + 3);
                linha.set(iFreq, 0);
                teste = true;
            } else if ("CPN".equals(nervo)) {
                linha.set(iAtivo, 1);
                linha.set(iInicio, TESTE_MS - intervaloMs);
                linha.set(iFim, TESTE_MS - intervaloMs + 3);
                linha.set(iFreq, 0);
                condicionante = true;
            }
        }
        assertThat(teste).as("o nervo tibial posterior, do pulso teste").isTrue();
        assertThat(condicionante).as("o nervo fibular comum, do condicionante").isTrue();

        return base.withDuration(DURACAO_MS);
    }
}
