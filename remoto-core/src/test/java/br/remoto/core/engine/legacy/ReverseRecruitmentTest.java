package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Recrutamento invertido na estimulação elétrica: o estímulo no nervo recruta as unidades pelo
 * limiar do <b>axônio</b>, que é menor nas fibras de maior diâmetro — exatamente as que o esforço
 * voluntário recrutaria por último.
 *
 * <p>Terceiro invariante fisiológico da Fase 3, e o complemento necessário de
 * {@link SizePrincipleTest}: os dois medem o mesmo pool e têm de dar ordens <b>opostas</b>. Um
 * modelo que só satisfizesse o princípio do tamanho estaria errado sobre eletroestimulação, e um
 * que só invertesse estaria errado sobre contração voluntária.
 *
 * <p><b>Medido com estímulo de 14 mA no tibial posterior</b>, com o comando descendente desligado
 * para que todo disparo seja evocado:
 *
 * <table border="1">
 * <caption>Onda M, 346 das 900 unidades do sóleo</caption>
 * <tr><th></th><th>recrutadas</th><th>silenciosas</th></tr>
 * <tr><td>limiar do axônio</td><td>10,596 a 13,998 mA</td><td>14,042 a 19,907 mA</td></tr>
 * <tr><td>reobase média</td><td><b>16,23 nA</b></td><td><b>8,03 nA</b></td></tr>
 * <tr><td>por tipo</td><td>50 FF, 50 FR, 246 S</td><td>554 S</td></tr>
 * </table>
 *
 * <p>A separação pelo limiar do axônio cai exatamente em 14 mA, e <b>todas</b> as FF e FR entram
 * enquanto a maioria das S fica de fora: a estimulação recruta o pool de cima para baixo.
 *
 * <p><b>Por que a janela de 7 a 12 ms.</b> Medindo o histograma de latências deste cenário
 * aparecem duas ondas bem separadas: disparos no <b>terminal</b> entre 8 e 10 ms, que são a
 * ativação direta do axônio pelo estímulo (onda M), e disparos no <b>soma</b> entre 15 e 18 ms,
 * que são o reflexo H — aferente, medula, motoneurônio. Sem separá-las, 898 das 900 unidades
 * "disparam" e a medida não diz nada sobre recrutamento elétrico. A janela isola a primeira.
 */
class ReverseRecruitmentTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");

    /** Entre o limiar mínimo (10,6 mA) e o máximo (19,9 mA) do pool, para recrutar parte dele. */
    private static final double ESTIMULO_MA = 14.0;
    private static final double INICIO_MS = 5.0;
    private static final double FIM_MS = 8.0;
    private static final double DURACAO_MS = 30.0;

    /** A onda M; o reflexo H chega no terminal só depois de 30 ms. */
    private static final double JANELA_INICIO_MS = 7.0;
    private static final double JANELA_FIM_MS = 12.0;

    @Test
    void oEstimuloRecrutaPeloLimiarDoAxonioEInverteAOrdemDoTamanho() throws Exception {
        Recorder r = new Recorder();
        new LegacyEngine(1).run(estimulado(), r);

        Map<Integer, Double> limiarAxonio = new TreeMap<>();
        Map<Integer, Double> reobase = new TreeMap<>();
        colunas(r, "tabela-motoneuronios-SOL", "unidade",
                Map.of("limiar_axonio[mA]", limiarAxonio, "reobase[nA]", reobase));

        Set<Integer> ondaM = unidadesNaJanela(r, "disparos-SOL", JANELA_INICIO_MS, JANELA_FIM_MS);
        List<Integer> silenciosas = limiarAxonio.keySet().stream()
                .filter(u -> !ondaM.contains(u))
                .toList();

        assertThat(ondaM.size())
                .as("a onda M tem de recrutar parte do pool: nem zero, nem todo mundo. Se o "
                        + "estímulo de %s mA deixou de separar, confira a faixa de "
                        + "limiar_axonio[mA] do pool", ESTIMULO_MA)
                .isBetween(50, limiarAxonio.size() - 50);

        double maiorRecrutada = ondaM.stream().mapToDouble(limiarAxonio::get).max().orElseThrow();
        double menorSilenciosa = silenciosas.stream().mapToDouble(limiarAxonio::get).min().orElseThrow();
        assertThat(maiorRecrutada)
                .as("o recrutamento elétrico segue o limiar do axônio e tem de separar limpo: "
                        + "nenhuma unidade de limiar maior pode disparar enquanto uma de limiar "
                        + "menor fica silenciosa")
                .isLessThan(menorSilenciosa);

        double reobaseRecrutadas = media(ondaM, reobase);
        double reobaseSilenciosas = media(silenciosas, reobase);
        assertThat(reobaseRecrutadas)
                .as("A INVERSÃO: as unidades que o estímulo recruta têm de ser as de reobase MAIOR "
                        + "— as que o esforço voluntário recrutaria por último (ver "
                        + "SizePrincipleTest). Medido: %.2f nA contra %.2f nA. Se esta asserção "
                        + "falhar com os dois valores próximos, a relação entre diâmetro do axônio "
                        + "e tamanho da unidade se perdeu", reobaseRecrutadas, reobaseSilenciosas)
                .isGreaterThan(reobaseSilenciosas * 1.5);
    }

    /** O cenário 17 sem comando descendente e com um pulso no tibial posterior. */
    private Scenario estimulado() throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(CENARIO), Scenario.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> tabelas = (Map<String, Object>) base.legacy().get("tables");

        // sem comando descendente, todo disparo é evocado pelo estímulo
        int desligados = 0;
        for (List<Object> linha : linhas(tabelas, "NEURON_TYPE")) {
            List<String> colunas = colunas(tabelas, "NEURON_TYPE");
            if ("CM_ext".equals(linha.get(colunas.indexOf("CD_NEURON_TYPE")))) {
                linha.set(colunas.indexOf("ACTIVE"), 0);
                desligados++;
            }
        }
        assertThat(desligados).as("linhas de comando descendente desligadas").isPositive();

        List<String> nervo = colunas(tabelas, "NERVE");
        int ligados = 0;
        for (List<Object> linha : linhas(tabelas, "NERVE")) {
            if ("PTN".equals(linha.get(nervo.indexOf("CD_NERVE")))) {
                linha.set(nervo.indexOf("ACTIVE"), 1);
                linha.set(nervo.indexOf("START"), INICIO_MS);
                linha.set(nervo.indexOf("STOP"), FIM_MS);
                linha.set(nervo.indexOf("PEAK"), ESTIMULO_MA);
                linha.set(nervo.indexOf("FREQUENCY"), 1.0);
                ligados++;
            }
        }
        assertThat(ligados).as("o nervo tibial posterior tem de estar no cenário").isPositive();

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

    /** Lê várias colunas numéricas de uma tabela do resultado, indexadas por {@code chave}. */
    private static void colunas(Recorder r, String tabela, String chave,
            Map<String, Map<Integer, Double>> destinos) {
        String csv = r.outputs.get(tabela);
        assertThat(csv).as("a tabela %s tem de estar no resultado", tabela).isNotNull();
        List<String> linhas = csv.lines().toList();
        List<String> cabecalho = List.of(linhas.get(0).split(","));
        int iChave = cabecalho.indexOf(chave);
        assertThat(iChave).as("coluna %s em %s", chave, tabela).isNotNegative();

        for (String linha : linhas.subList(1, linhas.size())) {
            String[] campos = linha.split(",");
            int unidade = Integer.parseInt(campos[iChave].trim());
            destinos.forEach((coluna, destino) -> {
                int i = cabecalho.indexOf(coluna);
                assertThat(i).as("coluna %s em %s", coluna, tabela).isNotNegative();
                destino.put(unidade, Double.parseDouble(campos[i].trim()));
            });
        }
    }

    private static Set<Integer> unidadesNaJanela(Recorder r, String serie, double de, double ate) {
        String csv = r.outputs.get(serie);
        assertThat(csv).as("a série %s tem de estar no resultado", serie).isNotNull();
        Set<Integer> unidades = new TreeSet<>();
        csv.lines().skip(1).forEach(linha -> {
            String[] campos = linha.split(",");
            double t = Double.parseDouble(campos[0].trim());
            if (t >= de && t <= ate) {
                unidades.add(Integer.parseInt(campos[1].trim()));
            }
        });
        return unidades;
    }

    private static double media(Iterable<Integer> unidades, Map<Integer, Double> valores) {
        List<Double> todos = new ArrayList<>();
        unidades.forEach(u -> todos.add(valores.get(u)));
        return todos.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
    }
}
