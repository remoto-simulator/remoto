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
 * Internal consistency of the public scenarios: a scenario cannot disagree with itself.
 *
 * <p>Two invariants, both checked without simulating and without depending on any paper:
 *
 * <ol>
 * <li><b>A — a mechanism on in some synapses and off in others, with the same parameters.</b> When
 * {@code TAU} and {@code VARIATION} are stored equal and only {@code DYNAMIC_TYPE} differs, the
 * parameter was written for all of them and the switch turned in some. It may be deliberate — and
 * sometimes it is —, but then it has to be written down.</li>
 * <li><b>B — the same type of interneuron with two thresholds in the same scenario.</b> It holds only
 * for interneurons ({@code IaIn}, {@code IbIn}, {@code gII}, {@code RC}), which are not specific to a
 * muscle. It does <b>not</b> hold for motoneurons: SOL and TA are different muscles, and different
 * thresholds between them are physiology, not a defect.</li>
 * </ol>
 *
 * <p>The scenarios already broke both when this test was written (2026-11-28), and still do, so it
 * comes with a list of what is known ({@value #CONHECIDAS}). Each line there is an open question to
 * whoever did the modelling, written in one place instead of spread over the scenario files.
 *
 * <p>The test fails both ways: a new asymmetry does not get in, and one that was corrected leaves a
 * dead line in the list, which fails too — so that repairing a scenario forces the removal of the
 * question that went with it.
 *
 * <p>To see the canonical lines of today, with the scenarios of each:
 * {@code -Dremoto.assimetrias.imprimir=true}. They are printed, and not written to the file, on
 * purpose: the value of the list is in the comments that explain each family, and a mode that
 * regenerated it would erase them.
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
     * C — along an afferent gradient, conduction velocity and electrical threshold run in opposite
     * directions.
     *
     * <p>It is the physiology of the axon: a larger diameter means faster conduction <b>and</b> a lower
     * threshold to electrical stimulation. The table keeps both as ranges interpolated along the
     * population, so the correlation is structural — it is enough that the ends of the two ranges have
     * slopes of opposite signs.
     *
     * <p>This invariant came from a doubt that proved unfounded: the threshold range of the database
     * decreases where Table 4 of Cisi &amp; Kohn 2008 increases, which looked like a defect. The
     * measurement showed that it is not — the correlation of velocity and threshold measured in a
     * simulation is −0.965, exactly the physiology expected, and the paper only numbers the population
     * in the other direction. What was left of the investigation is this invariant, which holds for
     * every afferent population of every public scenario and would catch at once a sign swapped by
     * accident.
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
