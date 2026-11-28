package br.remoto.core.scenario;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Coerência interna dos cenários públicos: um cenário não pode discordar de si mesmo.
 *
 * <p>Dois invariantes, os dois verificáveis sem simular e sem depender de artigo nenhum:
 *
 * <ol>
 * <li><b>A — mecanismo ligado em algumas sinapses e desligado em outras, com os mesmos
 * parâmetros.</b> Quando {@code TAU} e {@code VARIATION} estão gravados iguais e só o
 * {@code DYNAMIC_TYPE} difere, o parâmetro foi escrito para todas e a chave virada em parte
 * delas. Pode ser deliberado — e às vezes é —, mas aí tem de estar escrito.</li>
 * <li><b>B — o mesmo tipo de interneurônio com dois limiares dentro do mesmo cenário.</b> Vale
 * só para interneurônios ({@code IaIn}, {@code IbIn}, {@code gII}, {@code RC}), que não são
 * específicos de músculo. <b>Não</b> vale para motoneurônios: SOL e TA são músculos diferentes,
 * e limiares diferentes entre eles são fisiologia, não defeito.</li>
 * </ol>
 *
 * <p>Os 45 cenários de hoje já violam os dois, então o teste nasce com uma lista do que é
 * conhecido ({@value #CONHECIDAS}). Cada linha de lá é uma pergunta em aberto para quem fez a
 * modelagem, com a diferença de estar escrita num lugar em vez de espalhada por 45 arquivos JSON.
 *
 * <p>O teste falha nos dois sentidos: assimetria nova não entra, e assimetria corrigida deixa
 * linha morta na lista, que também falha — para que consertar um cenário obrigue a apagar a
 * pergunta correspondente.
 *
 * <p>Para ver as linhas canônicas de hoje: {@code -Dremoto.assimetrias.imprimir=true}. Elas são
 * impressas, e não gravadas, de propósito: o valor da lista está nos comentários que explicam
 * cada família, e um modo de regerar por cima os apagaria.
 */
class ScenarioConsistencyTest {

    static final String CONHECIDAS = "assimetrias-conhecidas.txt";

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    /** Interneurônios: não são específicos de músculo, ao contrário de FF, FR e S. */
    private static final Set<String> INTERNEURONIOS = Set.of("IaIn", "IbIn", "gII", "RC");

    /** Fibras aferentes, que têm gradiente de velocidade e de limiar de axônio. */
    private static final Set<String> AFERENTES = Set.of("Ia", "Ib", "II");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Test
    void naoEntramAssimetriasNovas() throws IOException {
        Map<String, Set<String>> encontradas = assimetrias();
        Set<String> conhecidas = conhecidas();

        if (Boolean.getBoolean("remoto.assimetrias.imprimir")) {
            encontradas.forEach((linha, cenarios) ->
                    System.out.printf("%s%n    # %d cenários: %s%n", linha, cenarios.size(),
                            resumo(cenarios)));
        }

        List<String> novas = encontradas.keySet().stream().filter(l -> !conhecidas.contains(l)).toList();

        assertThat(novas)
                .as("assimetrias que não estão em %s. Cada uma é um cenário discordando de si "
                        + "mesmo: ou é defeito, ou é decisão que precisa estar escrita. "
                        + "Cenários afetados: %s", CONHECIDAS,
                        novas.stream().map(l -> l + " -> " + resumo(encontradas.get(l))).toList())
                .isEmpty();
    }

    @Test
    void aListaNaoGuardaAssimetriaJaCorrigida() throws IOException {
        Set<String> encontradas = assimetrias().keySet();

        List<String> mortas = conhecidas().stream().filter(l -> !encontradas.contains(l)).toList();

        assertThat(mortas)
                .as("linhas de %s que nenhum cenário mais viola: a assimetria foi corrigida e a "
                        + "pergunta em aberto tem de sair da lista junto", CONHECIDAS)
                .isEmpty();
    }

    @Test
    void aListaEstaBemFormada() throws IOException {
        List<String> linhas = linhasDaLista();

        assertThat(linhas).as("a lista de assimetrias conhecidas não pode estar vazia").isNotEmpty();
        assertThat(linhas).as("linhas repetidas em %s", CONHECIDAS).doesNotHaveDuplicates();
        assertThat(linhas).allSatisfy(l ->
                assertThat(l).as("toda linha começa com o invariante que ela registra").matches("^[AB] \\| .*"));
    }

    /**
     * C — num gradiente aferente, velocidade de condução e limiar elétrico correm em sentidos
     * opostos.
     *
     * <p>É a fisiologia do axônio: diâmetro maior significa condução mais rápida <b>e</b> menor
     * limiar de excitação elétrica. A tabela guarda os dois como faixas interpoladas pela
     * população, então a correlação é estrutural — basta que as pontas das duas faixas tenham
     * inclinações de sinais opostos.
     *
     * <p>Este invariante nasceu de uma dúvida que se mostrou infundada: a faixa de limiar do banco
     * é decrescente onde a Tabela 4 de Cisi &amp; Kohn 2008 é crescente, o que parecia defeito. A
     * medição mostrou que não é — a correlação velocidade × limiar medida numa simulação é −0,965,
     * exatamente a fisiologia esperada, e o artigo apenas numera a população no sentido oposto.
     * O que sobrou da investigação foi este invariante, que passa hoje nas 540 populações
     * aferentes dos 45 cenários e pegaria na hora qualquer troca acidental de sinal.
     */
    @Test
    void velocidadeEhLimiarAferenteCorremEmSentidosOpostos() throws IOException {
        List<String> erradas = new ArrayList<>();

        for (Path arquivo : cenarios()) {
            Scenario cenario = mapper.readValue(Files.readAllBytes(arquivo), Scenario.class);
            String id = arquivo.getFileName().toString().replace(".json", "");

            for (Map<String, Object> linha : tabela(cenario, "NEURON_TYPE")) {
                if (!AFERENTES.contains(String.valueOf(linha.get("CD_NEURON_TYPE")))) {
                    continue;
                }
                double velocidade = diferenca(linha, "AXON_VELOCITY1", "AXON_VELOCITY2");
                double limiar = diferenca(linha, "AXON_THRESHOLD1", "AXON_THRESHOLD2");

                if (velocidade == 0 || limiar == 0 || (velocidade > 0) == (limiar > 0)) {
                    erradas.add("%s %s %s: velocidade %+.1f, limiar %+.1f".formatted(
                            id, linha.get("CD_NEURON_TYPE"), linha.get("CD_NUCLEUS"), velocidade, limiar));
                }
            }
        }

        assertThat(erradas)
                .as("populações aferentes em que velocidade e limiar não correm em sentidos opostos. "
                        + "Axônio mais grosso conduz mais rápido E tem limiar elétrico menor; os dois "
                        + "gradientes no mesmo sentido, ou um deles achatado, não são fisiológicos")
                .isEmpty();
    }

    // ----------------------------------------------------------------- os invariantes

    /** Linha canônica -> cenários que a produzem. */
    private Map<String, Set<String>> assimetrias() throws IOException {
        Map<String, Set<String>> achadas = new TreeMap<>();
        for (Path arquivo : cenarios()) {
            Scenario cenario = mapper.readValue(Files.readAllBytes(arquivo), Scenario.class);
            String id = arquivo.getFileName().toString().replace(".json", "");
            for (String linha : mecanismoLigadoEmParte(cenario)) {
                achadas.computeIfAbsent(linha, k -> new TreeSet<>()).add(id);
            }
            for (String linha : interneuronioComDoisLimiares(cenario)) {
                achadas.computeIfAbsent(linha, k -> new TreeSet<>()).add(id);
            }
        }
        return achadas;
    }

    /** A: mesma condutância, mesmos TAU e VARIATION, DYNAMIC_TYPE diferente. */
    private List<String> mecanismoLigadoEmParte(Scenario cenario) {
        Map<String, Map<String, Set<String>>> porParametros = new TreeMap<>();

        for (Map<String, Object> linha : tabela(cenario, "SYNAPTIC_DYNAMICS")) {
            String chave = "%s | tau=%s var=%s".formatted(
                    linha.get("CD_CONDUCTANCE_TYPE"), numero(linha.get("TAU")), numero(linha.get("VARIATION")));
            String aresta = "%s<-%s".formatted(linha.get("CD_NUCLEUS"), linha.get("CD_NUCLEUS_PRE"));
            porParametros.computeIfAbsent(chave, k -> new TreeMap<>())
                    .computeIfAbsent(String.valueOf(linha.get("DYNAMIC_TYPE")), k -> new TreeSet<>())
                    .add(aresta);
        }

        List<String> linhas = new ArrayList<>();
        porParametros.forEach((parametros, porChave) -> {
            if (porChave.size() > 1) {
                StringBuilder sb = new StringBuilder("A | ").append(parametros);
                porChave.forEach((tipo, arestas) ->
                        sb.append(" | ").append(tipo).append('=').append(String.join(",", arestas)));
                linhas.add(sb.toString());
            }
        });
        return linhas;
    }

    /** B: um tipo de interneurônio com mais de uma faixa de limiar no mesmo cenário. */
    private List<String> interneuronioComDoisLimiares(Scenario cenario) {
        Map<String, Map<String, Set<String>>> porTipo = new TreeMap<>();

        for (Map<String, Object> linha : tabela(cenario, "NEURON_TYPE")) {
            String tipo = String.valueOf(linha.get("CD_NEURON_TYPE"));
            if (!INTERNEURONIOS.contains(tipo)) {
                continue;
            }
            String faixa = "%s-%s".formatted(numero(linha.get("THRESHOLD1")), numero(linha.get("THRESHOLD2")));
            porTipo.computeIfAbsent(tipo, k -> new TreeMap<>())
                    .computeIfAbsent(faixa, k -> new TreeSet<>())
                    .add(String.valueOf(linha.get("CD_NUCLEUS")));
        }

        List<String> linhas = new ArrayList<>();
        porTipo.forEach((tipo, porFaixa) -> {
            if (porFaixa.size() > 1) {
                StringBuilder sb = new StringBuilder("B | ").append(tipo);
                porFaixa.forEach((faixa, nucleos) ->
                        sb.append(" | ").append(faixa).append('@').append(String.join(",", nucleos)));
                linhas.add(sb.toString());
            }
        });
        return linhas;
    }

    // ----------------------------------------------------------------- leitura

    private static List<Path> cenarios() throws IOException {
        try (Stream<Path> arquivos = Files.list(SCENARIOS)) {
            return arquivos.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
        }
    }

    /** Uma tabela do banco original como lista de linhas nome -> valor. */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> tabela(Scenario cenario, String nome) {
        Object tabelas = cenario.legacy() == null ? null : cenario.legacy().get("tables");
        if (!(tabelas instanceof Map<?, ?> m) || !(m.get(nome) instanceof Map<?, ?> t)) {
            return List.of();
        }
        List<String> colunas = (List<String>) t.get("columns");
        List<List<Object>> linhas = (List<List<Object>>) t.get("rows");
        if (colunas == null || linhas == null) {
            return List.of();
        }

        List<Map<String, Object>> saida = new ArrayList<>(linhas.size());
        for (List<Object> linha : linhas) {
            Map<String, Object> mapa = new LinkedHashMap<>();
            for (int i = 0; i < colunas.size() && i < linha.size(); i++) {
                mapa.put(colunas.get(i), linha.get(i));
            }
            saida.add(mapa);
        }
        return saida;
    }

    /** Inclinação de uma faixa: quanto o segundo valor está acima do primeiro. */
    private static double diferenca(Map<String, Object> linha, String de, String para) {
        return ((Number) linha.get(para)).doubleValue() - ((Number) linha.get(de)).doubleValue();
    }

    /** 200 e 200.0 são o mesmo valor: o JSON dos cenários guarda os dois jeitos. */
    private static String numero(Object valor) {
        if (valor instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isFinite(d) && d == Math.rint(d)) {
                return String.valueOf((long) d);
            }
            return String.valueOf(d);
        }
        return String.valueOf(valor);
    }

    private static Set<String> conhecidas() throws IOException {
        return new LinkedHashSet<>(linhasDaLista());
    }

    private static List<String> linhasDaLista() throws IOException {
        try (InputStream in = ScenarioConsistencyTest.class.getResourceAsStream(CONHECIDAS)) {
            if (in == null) {
                throw new IllegalStateException("não achei " + CONHECIDAS + " no classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::strip)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .toList();
        }
    }

    private static String resumo(Set<String> cenarios) {
        List<String> lista = List.copyOf(cenarios);
        return lista.size() <= 3 ? String.join(", ", lista)
                : String.join(", ", lista.subList(0, 3)) + " e outros " + (lista.size() - 3);
    }
}
