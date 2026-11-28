package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os 45 cenários públicos, que são os que as pessoas rodam.
 *
 * <p>Até aqui o golden master do repositório cobria o cenário 17, o 24 e o 42 e as 30
 * configurações do banco legado — e <b>nenhum dos 45 cenários públicos</b>. Não é a mesma coisa:
 * para os cenários 24 e 42, a configuração do banco e o cenário público diferem em
 * {@code NEURON_TYPE.DISTRIBUTION} ({@code Gm} contra {@code P}), porque a ordem do processo gama
 * nunca foi gravada pelo {@code ConfigurationDAO} original e no banco o trato descendente só
 * dispara em t = 0. O efeito é enorme: a configuração 24 do banco não dispara em duração nenhuma,
 * enquanto o cenário público 24 dá 92.074 disparos no sóleo em 30 s. Ver
 * {@code campanha/fase2/RESUMO-2-convergencia.md}.
 *
 * <p>Este teste fecha essa lacuna de duas formas, porque hash sozinho não basta — foi um golden
 * master de hash que deixou passar a regressão de 2016:
 *
 * <ol>
 * <li><b>Hash</b> das saídas de cada cenário, para pegar mudança não intencional.</li>
 * <li><b>Asserções de sanidade</b> que não dependem de referência: nada de NaN nem de infinito,
 * força nunca negativa, disparo nunca fora da janela simulada. Um hash novo passa a ser aceito só
 * se as saídas também forem sãs — um hash de lixo reproduzível continuaria verde sem isto.</li>
 * </ol>
 *
 * <p><b>Limite declarado:</b> a janela é de {@value #SHORT_RUN_MS} ms, escolhida pelo custo no CI,
 * e vários cenários não exercitam nada nela — o 42, por exemplo, só tem comando descendente a
 * partir de 3000 ms. O censo de quais cenários produzem atividade e em que janela está em
 * {@code campanha/fase2/censo-de-atividade.txt}. Este teste é uma rede contra regressão de
 * configuração e de dinâmica inicial, e <b>não</b> prova que um cenário faça o que o nome dele diz.
 *
 * <p>Para gerar as referências: {@code -Dremoto.cenarios.imprimir=true}.
 */
class PublicScenariosTest {

    /** A mesma janela curta do golden master antigo, pelo mesmo motivo: custo no CI. */
    private static final double SHORT_RUN_MS = 40;

    /**
     * Quanto um instante pode passar da janela sem contar como violacao: um passo de integracao,
     * para o arredondamento da ultima amostra. Atraso de conducao e bem maior que isso e aparece
     * como violacao de proposito, para ficar registrado.
     */
    private static final double TOLERANCIA_DE_INSTANTE_MS = 0.05;

    private static final String REFERENCIAS = "public-scenarios.properties";
    private static final String SANIDADE = "sanidade-conhecida.txt";
    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static Stream<Path> cenariosPublicos() throws IOException {
        try (Stream<Path> arquivos = Files.list(SCENARIOS)) {
            return arquivos.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /**
     * Sanidade e hash na mesma execução, de propósito: dois testes paramétricos rodariam os 45
     * cenários duas vezes, e o custo no CI dobraria sem ganhar cobertura.
     *
     * <p>A sanidade é conferida <b>antes</b> do hash: se as saídas estão insanas, saber que o
     * hash bate não interessa — é justamente o caso em que uma referência nunca deveria ter sido
     * aceita.
     */
    @ParameterizedTest
    @MethodSource("cenariosPublicos")
    void cadaCenarioPublicoRodaEBateComAReferencia(Path arquivo) throws Exception {
        String id = arquivo.getFileName().toString().replace(".json", "");
        Recorder r = roda(arquivo);

        assertThat(r.outputs).as("o cenário %s não produziu saída nenhuma", id).isNotEmpty();

        Set<String> tipos = new TreeSet<>();
        r.outputs.forEach((nome, csv) -> tipos.addAll(sanidade(nome, csv)));

        Set<String> conhecidas = sanidadeConhecida().getOrDefault(id, Set.of());
        List<String> novas = tipos.stream().filter(x -> !conhecidas.contains(x)).toList();
        List<String> mortas = conhecidas.stream().filter(x -> !tipos.contains(x)).toList();

        assertThat(novas)
                .as("violacoes de sanidade novas no cenario %s; cada uma e um defeito ou uma "
                        + "decisao que precisa estar escrita em %s", id, SANIDADE)
                .isEmpty();
        assertThat(mortas)
                .as("violacoes listadas em %s que o cenario %s nao comete mais: a linha tem de "
                        + "sair da lista junto", SANIDADE, id)
                .isEmpty();

        String hash = r.sha256();
        if (Boolean.getBoolean("remoto.cenarios.imprimir")) {
            System.out.printf("%s=%s%n", id, hash);
            return;
        }

        String esperado = referencias().getProperty(id);
        assertThat(esperado)
                .as("cenário público %s sem referência em %s; gere com "
                        + "-Dremoto.cenarios.imprimir=true e explique no commit", id, REFERENCIAS)
                .isNotNull();
        assertThat(hash)
                .as("golden master do cenário público %s (valor atual: %s)", id, hash)
                .isEqualTo(esperado);
    }

    @Test
    void aListaDeReferenciasNaoTemCenarioQueNaoExisteMais() throws Exception {
        List<String> existem = cenariosPublicos()
                .map(p -> p.getFileName().toString().replace(".json", ""))
                .toList();

        List<String> fantasmas = referencias().stringPropertyNames().stream()
                .filter(id -> !existem.contains(id))
                .sorted()
                .toList();

        assertThat(fantasmas)
                .as("referências em %s de cenários que não estão mais em scenarios/", REFERENCIAS)
                .isEmpty();
    }

    // ----------------------------------------------------------------- sanidade

    /**
     * O que vale para qualquer saida, sem precisar de referencia, devolvido como <b>tipo</b> de
     * violacao e nao como mensagem solta: e o tipo que entra na lista de conhecidas.
     *
     * <ul>
     * <li>{@code valor-nao-finito} — NaN ou infinito em qualquer serie. Nenhum cenario publico
     * viola isto hoje, e e o que mais importa que continue assim.</li>
     * <li>{@code forca-negativa} — musculo traciona, nao empurra. Na implementacao de Hill a
     * forca total e a soma de quatro termos, e o viscoso e negativo em encurtamento rapido: com
     * ativacao quase nula a soma fica negativa. Grampear em zero mudaria a dinamica da
     * articulacao, porque essa forca realimenta a aceleracao — e decisao de modelagem.</li>
     * <li>{@code evento-fora-da-janela} — instante alem da duracao simulada. Para os trens de
     * chegada na placa motora isso e esperado em parte, porque o instante registrado e o da
     * chegada e inclui o atraso de conducao a partir de um disparo ocorrido dentro da janela.
     * O que <b>nao</b> esta explicado e a magnitude em alguns tratos descendentes: em
     * {@code projectfr-antidromic-stimulation} ha evento em 218,9 ms numa corrida de 40 ms, muito
     * alem de qualquer atraso de conducao.</li>
     * </ul>
     */
    private static List<String> sanidade(String nome, String csv) {
        List<String> tipos = new ArrayList<>();
        boolean forca = nome.startsWith("forca-");
        boolean temporal = forca || nome.startsWith("disparos-") || nome.startsWith("emg-")
                || nome.equals("torque");

        String[] linhas = csv.split("\n");
        for (int i = 1; i < linhas.length; i++) {
            String[] campos = linhas[i].split(",");
            if (campos.length < 2) {
                continue;
            }
            double t;
            double v;
            try {
                t = Double.parseDouble(campos[0]);
                v = Double.parseDouble(campos[1]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (!Double.isFinite(t) || !Double.isFinite(v)) {
                tipos.add("valor-nao-finito");
            } else {
                if (temporal && (t < 0 || t > SHORT_RUN_MS + TOLERANCIA_DE_INSTANTE_MS)) {
                    tipos.add("evento-fora-da-janela");
                }
                if (forca && v < 0) {
                    tipos.add("forca-negativa");
                }
            }
        }
        return tipos.stream().distinct().toList();
    }

    // ----------------------------------------------------------------- apoio

    private Recorder roda(Path arquivo) throws IOException {
        Scenario scenario = mapper.readValue(Files.readAllBytes(arquivo), Scenario.class)
                .withDuration(SHORT_RUN_MS);
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** Cenario -> tipos de violacao de sanidade que ele comete hoje. */
    private static Map<String, Set<String>> sanidadeConhecida() throws IOException {
        Map<String, Set<String>> mapa = new TreeMap<>();
        try (InputStream in = PublicScenariosTest.class.getResourceAsStream(SANIDADE)) {
            if (in == null) {
                throw new IllegalStateException("nao achei " + SANIDADE + " no classpath");
            }
            new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::strip)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .forEach(l -> {
                        String[] partes = l.split("\\s*\\|\\s*");
                        if (partes.length == 2) {
                            mapa.computeIfAbsent(partes[0], k -> new TreeSet<>()).add(partes[1]);
                        }
                    });
        }
        return mapa;
    }

    private static Properties referencias() throws IOException {
        Properties p = new Properties();
        try (InputStream in = PublicScenariosTest.class.getResourceAsStream(REFERENCIAS)) {
            if (in == null) {
                throw new IllegalStateException("não achei " + REFERENCIAS + " no classpath");
            }
            p.load(in);
        }
        return p;
    }
}
