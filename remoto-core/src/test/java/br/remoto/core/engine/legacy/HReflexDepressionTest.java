package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Depressão do reflexo H por estimulação repetida — e o achado de que ela está <b>desligada para o
 * sóleo</b> em todos os cenários publicados que a ligam para os outros músculos.
 *
 * <p>Quinto invariante fisiológico da Fase 3.
 *
 * <p><b>O achado.</b> A tabela `SYNAPTIC_DYNAMICS` guarda, por par de núcleos, se a sinapse é
 * deprimente (`D`), facilitadora ou nenhuma (`N`). Varrendo os 45 cenários públicos pela via
 * homônima Ia→MN — a que produz o reflexo H:
 *
 * <ul>
 *   <li><b>31 cenários</b>: nenhuma via homônima com depressão;</li>
 *   <li><b>13 cenários</b>: LG, MG e TA com `D`, e <b>SOL com `N`</b>;</li>
 *   <li><b>1 cenário</b>: só TA com `D`.</li>
 * </ul>
 *
 * <p>Em <b>13 de 13</b> cenários que ligam a depressão homônima, o sóleo é a <b>única</b> exceção.
 * Isso importa porque o reflexo H do sóleo é a preparação padrão da neurofisiologia humana: quem
 * tentar reproduzir depressão pós-ativação com ele não vê depressão nenhuma, e pode concluir que o
 * modelo não a reproduz.
 *
 * <p><b>O mecanismo funciona.</b> Medido com estímulo de 12 mA a 5 Hz no tibial posterior,
 * intensidade submáxima (315 das 900 unidades no primeiro reflexo):
 *
 * <table border="1">
 * <caption>Fração de platô do reflexo H</caption>
 * <tr><th>SOL←SOL Ia→MN</th><th>primeiro</th><th>platô</th><th>fração</th></tr>
 * <tr><td>`N`, como publicado</td><td>315</td><td>315</td><td><b>1,000</b></td></tr>
 * <tr><td>`D`, τ 1500 ms, variação 11%</td><td>315</td><td>51</td><td><b>0,162</b></td></tr>
 * </table>
 *
 * <p>A forma fechada do código prevê que a <b>condutância</b> caia a 0,564 nessas condições; o
 * <b>reflexo</b> cai a 0,162 porque a curva de recrutamento é íngreme — 0 unidades em 10 mA, 315
 * em 12, 898 em 14 —, então reduzir a condutância em 44% tira 84% das unidades. A amplificação é
 * esperada e fisiologicamente sensata.
 *
 * <p>Este teste guarda as duas metades: que o mecanismo deprime quando ligado, e que a
 * configuração publicada do sóleo não o liga. Se alguém ligar a depressão do sóleo nos cenários, a
 * segunda asserção falha — e é exatamente aí que se quer uma conversa, não um teste silencioso.
 */
class HReflexDepressionTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");

    /** Submáximo: 0 unidades em 10 mA, 315 em 12, 898 em 14. */
    private static final double ESTIMULO_MA = 12.0;
    private static final double PRIMEIRO_MS = 100.0;
    private static final double INTERVALO_MS = 200.0;   // 5 Hz
    private static final double DURACAO_MS = 2000.0;
    private static final int ESTIMULOS = 10;

    /** O reflexo H chega ao soma entre 10 e 12 ms; a janela cobre com folga. */
    private static final double JANELA_DE = 8.0;
    private static final double JANELA_ATE = 16.0;

    @Test
    void semDepressaoNoSoleoOReflexoHNaoDeprime() throws Exception {
        List<Integer> reflexos = reflexos(false);

        assertThat(reflexos.get(0))
                .as("o primeiro reflexo tem de ser submáximo para a medida ter o que deprimir")
                .isBetween(100, 800);

        double fracao = plato(reflexos) / (double) reflexos.get(0);
        assertThat(fracao)
                .as("Como os cenários estão publicados, a via Ia→MN homônima do sóleo tem "
                        + "DYNAMIC_TYPE = N e o reflexo H NÃO deprime: medido %.3f de fração de "
                        + "platô. Se esta asserção falhar, alguém ligou a depressão do sóleo — o "
                        + "que pode ser certo, mas muda todo cenário com reflexo H e precisa de "
                        + "conversa, não de um teste atualizado em silêncio", fracao)
                .isGreaterThan(0.95);
    }

    @Test
    void comDepressaoLigadaOReflexoHDeprimeAteUmPlato() throws Exception {
        List<Integer> reflexos = reflexos(true);

        assertThat(reflexos.get(0))
                .as("o primeiro reflexo, antes de qualquer depressão")
                .isBetween(100, 800);

        double fracao = plato(reflexos) / (double) reflexos.get(0);
        assertThat(fracao)
                .as("ligada a depressão (τ 1500 ms, variação 11%%) e estimulando a 5 Hz, o reflexo "
                        + "H tem de cair a uma fração estável bem abaixo do primeiro: medido "
                        + "%.3f. O mecanismo existe e funciona; o que os cenários publicados não "
                        + "fazem é ligá-lo para o sóleo", fracao)
                .isLessThan(0.5);
    }

    /** O tamanho do reflexo H em cada estímulo do trem. */
    private static List<Integer> reflexos(boolean deprimirSoleo) throws Exception {
        Recorder r = new Recorder();
        new LegacyEngine(1).run(cenario(deprimirSoleo), r);

        String csv = r.outputs.get("disparos-soma-SOL");
        assertThat(csv).as("a série de disparos do soma do sóleo").isNotNull();
        List<Double> instantes = csv.lines().skip(1)
                .map(linha -> Double.parseDouble(linha.split(",")[0].trim()))
                .sorted()
                .toList();

        List<Integer> reflexos = new ArrayList<>();
        for (int i = 0; i < ESTIMULOS; i++) {
            double estimulo = PRIMEIRO_MS + i * INTERVALO_MS;
            int n = 0;
            for (double t : instantes) {
                if (t >= estimulo + JANELA_DE && t <= estimulo + JANELA_ATE) {
                    n++;
                }
            }
            reflexos.add(n);
        }
        return reflexos;
    }

    /** A média dos quatro últimos: a 5 Hz o platô é alcançado por volta do sétimo estímulo. */
    private static double plato(List<Integer> reflexos) {
        return reflexos.subList(reflexos.size() - 4, reflexos.size()).stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElseThrow();
    }

    private static Scenario cenario(boolean deprimirSoleo) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(CENARIO), Scenario.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> tabelas = (Map<String, Object>) base.legacy().get("tables");

        // sem comando descendente: todo disparo do soma é evocado pelo estímulo
        List<String> neuronio = colunas(tabelas, "NEURON_TYPE");
        for (List<Object> linha : linhas(tabelas, "NEURON_TYPE")) {
            if ("CM_ext".equals(linha.get(neuronio.indexOf("CD_NEURON_TYPE")))) {
                linha.set(neuronio.indexOf("ACTIVE"), 0);
            }
        }

        List<String> nervo = colunas(tabelas, "NERVE");
        for (List<Object> linha : linhas(tabelas, "NERVE")) {
            if ("PTN".equals(linha.get(nervo.indexOf("CD_NERVE")))) {
                linha.set(nervo.indexOf("ACTIVE"), 1);
                linha.set(nervo.indexOf("START"), PRIMEIRO_MS);
                linha.set(nervo.indexOf("STOP"), DURACAO_MS);
                linha.set(nervo.indexOf("PEAK"), ESTIMULO_MA);
                linha.set(nervo.indexOf("FREQUENCY"), 1000.0 / INTERVALO_MS);
            }
        }

        if (deprimirSoleo) {
            List<String> dinamica = colunas(tabelas, "SYNAPTIC_DYNAMICS");
            int ligadas = 0;
            for (List<Object> linha : linhas(tabelas, "SYNAPTIC_DYNAMICS")) {
                boolean homonimaDoSoleo = "SOL".equals(linha.get(dinamica.indexOf("CD_NUCLEUS")))
                        && "SOL".equals(linha.get(dinamica.indexOf("CD_NUCLEUS_PRE")))
                        && String.valueOf(linha.get(dinamica.indexOf("CD_CONDUCTANCE_TYPE")))
                                .contains("Ia-MN");
                if (homonimaDoSoleo) {
                    linha.set(dinamica.indexOf("DYNAMIC_TYPE"), "D");
                    linha.set(dinamica.indexOf("TAU"), 1500);
                    linha.set(dinamica.indexOf("VARIATION"), 11);
                    ligadas++;
                }
            }
            assertThat(ligadas)
                    .as("linhas Ia→MN homônimas do sóleo na tabela de dinâmica sináptica")
                    .isEqualTo(3);
        }

        return base.withDuration(DURACAO_MS);
    }

    @SuppressWarnings("unchecked")
    private static List<String> colunas(Map<String, Object> tabelas, String tabela) {
        return (List<String>) ((Map<String, Object>) tabelas.get(tabela)).get("columns");
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> linhas(Map<String, Object> tabelas, String tabela) {
        return (List<List<Object>>) ((Map<String, Object>) tabelas.get(tabela)).get("rows");
    }
}
