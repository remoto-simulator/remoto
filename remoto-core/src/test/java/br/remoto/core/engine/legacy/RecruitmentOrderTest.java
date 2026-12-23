package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Princípio do tamanho (Henneman): sob um acionamento crescente, as unidades motoras são
 * recrutadas em ordem de reobase.
 *
 * <p>É o primeiro invariante fisiológico da suíte e, até 29/11/2026, <b>nunca tinha
 * sido medido</b> — embora a tabela que o ReMoto já exporta, {@code tabela-motoneuronios-MG},
 * traga a coluna {@code reobase[nA]} de cada unidade, e o cenário que o exercita,
 * {@code legacy-current-ramp-mg}, esteja publicado desde sempre.
 *
 * <p><b>O que foi medido na rodada completa de 6000 ms:</b> 377 das 600 unidades do gastrocnêmio
 * medial recrutadas, correlação de postos entre reobase e instante do primeiro disparo de
 * <b>1,0000</b>, <b>zero</b> pares em ordem invertida entre 70.876, e separação limpa — toda
 * recrutada com reobase entre 5,54 e 19,90 nA, toda não recrutada entre 20,05 e 41,02 nA. As
 * faixas de <i>tempo</i> dos tipos S e FR se sobrepõem (a última S dispara em 2814 ms e a primeira
 * FR em 2734 ms), e mesmo assim a ordem por <i>reobase</i> é exata: o recrutamento segue a
 * reobase, não o rótulo do tipo.
 *
 * <p><b>O que este teste NÃO prova, e isto importa.</b> Em {@code legacy-current-ramp-mg} a mesma corrente
 * é injetada no soma de <i>todas</i> as unidades, sem sinapse e sem ruído. Nessas condições a
 * ordem de recrutamento é determinada pela reobase <b>por construção</b>, e uma correlação
 * perfeita é o esperado — não é evidência de que o modelo reproduza recrutamento fisiológico sob
 * acionamento sináptico, onde o ruído causa inversões. O que este teste guarda é que o cálculo da
 * reobase e o mecanismo de recrutamento continuem coerentes entre si.
 *
 * <p>Usa os disparos do <b>soma</b> e não os do terminal: a latência axonal depende da velocidade
 * de condução, que correlaciona com o tamanho da unidade, e isso confundiria a medida com o
 * próprio efeito procurado.
 */
class RecruitmentOrderTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "legacy-current-ramp-mg.json");

    /** A rampa sobe de 0 a 20 nA em 4 s; em 4000 ms as 377 unidades recrutáveis já entraram. */
    private static final double DURACAO_MS = 4000;

    /**
     * Uma rodada só para os dois invariantes. São 35 s de simulação, e eles medem a mesma coisa
     * por dois ângulos — a ordem de recrutamento e a ordem das taxas no mesmo pool —, então rodar
     * a rampa duas vezes no CI seria desperdício sem ganho de cobertura. É o mesmo critério que
     * {@code PublicScenariosTest} usa para juntar sanidade e hash.
     */
    private static Recorder resultado;

    @BeforeAll
    static void rodaARampa() throws Exception {
        Scenario cenario = new JsonCodec()
                .fromBytes(Files.readAllBytes(CENARIO), Scenario.class)
                .withDuration(DURACAO_MS);
        resultado = new Recorder();
        new LegacyEngine(1).run(cenario, resultado);
    }

    @Test
    void asUnidadesSaoRecrutadasEmOrdemDeReobase() {
        Recorder r = resultado;

        Map<Integer, Double> reobase = new TreeMap<>();
        coluna(r, "tabela-motoneuronios-MG", "unidade", "reobase[nA]", reobase);

        Map<Integer, Double> primeiro = primeiroDisparo(r, "disparos-soma-MG");

        assertThat(primeiro.size())
                .as("a rampa tem de recrutar unidades suficientes para a medida valer algo; se "
                        + "cair muito, confira se a corrente injetada ou a duração mudaram")
                .isGreaterThan(100);

        List<Integer> recrutadas = new ArrayList<>(primeiro.keySet());
        int invertidos = 0;
        int pares = 0;
        for (int i = 0; i < recrutadas.size(); i++) {
            for (int j = i + 1; j < recrutadas.size(); j++) {
                int a = recrutadas.get(i);
                int b = recrutadas.get(j);
                double dReobase = reobase.get(a) - reobase.get(b);
                double dInstante = primeiro.get(a) - primeiro.get(b);
                pares++;
                if (dReobase * dInstante < 0) {
                    invertidos++;
                }
            }
        }

        assertThat(100.0 * invertidos / pares)
                .as("pares de unidades recrutadas fora da ordem de reobase: %d de %d. Com corrente "
                        + "idêntica em todas as unidades e sem ruído, a ordem é determinada pela "
                        + "reobase e qualquer inversão indica incoerência entre o cálculo da "
                        + "reobase e o mecanismo de disparo", invertidos, pares)
                .isLessThan(0.1);

        double maiorRecrutada = recrutadas.stream().mapToDouble(reobase::get).max().orElseThrow();
        double menorNaoRecrutada = reobase.entrySet().stream()
                .filter(e -> !primeiro.containsKey(e.getKey()))
                .mapToDouble(Map.Entry::getValue)
                .min()
                .orElse(Double.POSITIVE_INFINITY);

        assertThat(maiorRecrutada)
                .as("o recrutamento tem de separar limpo: nenhuma unidade de reobase maior pode "
                        + "disparar enquanto uma de reobase menor continua silenciosa")
                .isLessThan(menorNaoRecrutada);
    }


    /**
     * Ordenação das taxas, a "casca de cebola" de De Luca: as unidades recrutadas primeiro
     * mantêm taxa de disparo <b>maior</b> que as recrutadas depois, em toda a faixa de esforço, e
     * as curvas de taxa não se cruzam.
     *
     * <p>Quarto invariante fisiológico da Fase 3. É o que distingue um pool de motoneurônios de
     * uma coleção de osciladores independentes, e muitos modelos o violam — produzem o contrário,
     * com as unidades recrutadas depois disparando mais rápido.
     *
     * <p><b>Medido ao longo da contração inteira:</b>
     *
     * <table border="1">
     * <caption>Correlação de postos entre ordem de recrutamento e taxa instantânea</caption>
     * <tr><th>t (ms)</th><th>ativas</th><th>faixa</th><th>Spearman</th><th>maior cruzamento</th></tr>
     * <tr><td>2000</td><td>186</td><td>12,4 a 22,6 Hz</td><td>−0,9938</td><td>0,39 Hz</td></tr>
     * <tr><td>4000</td><td>377</td><td>12,6 a 42,6 Hz</td><td>−0,9991</td><td>0,90 Hz</td></tr>
     * <tr><td>5800</td><td>377</td><td>12,6 a 42,2 Hz</td><td>−0,9992</td><td>0,85 Hz</td></tr>
     * </table>
     *
     * <p><b>Os cruzamentos que existem são ruído do estimador, não violação.</b> Em t = 4000 ms,
     * 865 dos 70.876 pares aparecem fora de ordem — mas o maior deles difere em <b>0,90 Hz</b>
     * numa faixa de 30 Hz, a mediana difere em 0,15 Hz, e eles ficam entre vizinhas na ordem de
     * recrutamento (mediana de 4 posições em 377). <b>Nenhum</b> cruzamento passa de 1 Hz. Taxa
     * instantânea medida como 1/ISI é grosseira: duas unidades com taxas quase iguais trocam de
     * lugar por acaso. Contar cruzamentos sem olhar a magnitude daria "1,2% de violação" e seria
     * uma leitura errada.
     */
    @Test
    void asTaxasSeOrdenamPelaOrdemDeRecrutamentoSemSeCruzar() {
        Map<Integer, List<Double>> trens = trens(resultado, "disparos-soma-MG");
        List<Integer> ordem = new ArrayList<>(trens.keySet());
        ordem.sort((a, b) -> Double.compare(trens.get(a).get(0), trens.get(b).get(0)));

        double instante = DURACAO_MS * 0.9;
        List<Integer> ativas = new ArrayList<>();
        List<Double> taxas = new ArrayList<>();
        for (Integer unidade : ordem) {
            Double taxa = taxaInstantanea(trens.get(unidade), instante);
            if (taxa != null) {
                ativas.add(unidade);
                taxas.add(taxa);
            }
        }

        assertThat(ativas.size())
                .as("unidades ativas em %s ms: sem um pool ativo a ordenação não significa nada",
                        instante)
                .isGreaterThan(100);

        double menor = taxas.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
        double maior = taxas.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
        assertThat(maior / menor)
                .as("a faixa de taxas tem de ser ampla (medido: %.2f a %.2f Hz), senão o teste "
                        + "compara unidades que disparam todas igual e passa por vacuidade",
                        menor, maior)
                .isGreaterThan(2);

        double maiorCruzamento = 0;
        for (int i = 0; i < taxas.size(); i++) {
            for (int j = i + 1; j < taxas.size(); j++) {
                maiorCruzamento = StrictMath.max(maiorCruzamento, taxas.get(j) - taxas.get(i));
            }
        }
        assertThat(maiorCruzamento)
                .as("a unidade recrutada antes não pode disparar mais devagar que uma recrutada "
                        + "depois. O limite de 2 Hz é folga sobre o maior cruzamento medido, de "
                        + "0,90 Hz, que é ruído de medir taxa como 1/ISI — uma violação de verdade "
                        + "da casca de cebola apareceria na escala da faixa, que é de 30 Hz")
                .isLessThan(2.0);
    }

    /** Lê duas colunas de uma tabela do resultado para um mapa chave -> valor. */
    private static void coluna(Recorder r, String tabela, String chave, String valor,
            Map<Integer, Double> destino) {
        String csv = r.outputs.get(tabela);
        assertThat(csv).as("a tabela %s tem de estar no resultado", tabela).isNotNull();
        List<String> linhas = csv.lines().toList();
        List<String> cabecalho = List.of(linhas.get(0).split(","));
        int iChave = cabecalho.indexOf(chave);
        int iValor = cabecalho.indexOf(valor);
        assertThat(iChave).as("coluna %s em %s", chave, tabela).isNotNegative();
        assertThat(iValor).as("coluna %s em %s", valor, tabela).isNotNegative();
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] campos = linha.split(",");
            destino.put(Integer.parseInt(campos[iChave].trim()), Double.parseDouble(campos[iValor].trim()));
        }
    }

    /** Unidade -> instante do primeiro disparo dela. */
    private static Map<Integer, Double> primeiroDisparo(Recorder r, String serie) {
        String csv = r.outputs.get(serie);
        assertThat(csv).as("a série %s tem de estar no resultado", serie).isNotNull();
        Map<Integer, Double> primeiro = new TreeMap<>();
        csv.lines().skip(1).forEach(linha -> {
            String[] campos = linha.split(",");
            double t = Double.parseDouble(campos[0].trim());
            int unidade = Integer.parseInt(campos[1].trim());
            primeiro.merge(unidade, t, Math::min);
        });
        return primeiro;
    }

    /** Unidade -> instantes de disparo dela, ordenados. */
    private static Map<Integer, List<Double>> trens(Recorder r, String serie) {
        String csv = r.outputs.get(serie);
        assertThat(csv).as("a série %s tem de estar no resultado", serie).isNotNull();
        Map<Integer, List<Double>> trens = new TreeMap<>();
        csv.lines().skip(1).forEach(linha -> {
            String[] campos = linha.split(",");
            trens.computeIfAbsent(Integer.parseInt(campos[1].trim()), k -> new ArrayList<>())
                    .add(Double.parseDouble(campos[0].trim()));
        });
        trens.values().forEach(t -> t.sort(null));
        return trens;
    }

    /** 1/ISI do par de disparos que contém {@code t}, ou null se a unidade não está ativa ali. */
    private static Double taxaInstantanea(List<Double> disparos, double t) {
        for (int i = 1; i < disparos.size(); i++) {
            if (disparos.get(i - 1) <= t && t <= disparos.get(i)) {
                return 1000.0 / (disparos.get(i) - disparos.get(i - 1));
            }
        }
        return null;
    }
}
