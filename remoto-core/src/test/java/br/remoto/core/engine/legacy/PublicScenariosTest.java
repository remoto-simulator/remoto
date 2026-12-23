package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The public scenarios, which are the ones people run.
 *
 * <p>Until this test (2026-11-28), the golden master of the repository covered scenarios 17, 24 and
 * 42 and the 30 configurations, all as the old database has them — and <b>no public scenario</b>. It
 * is not the same thing: for scenarios 24 and 42, the configuration of the database and the public
 * scenario differ in {@code NEURON_TYPE.DISTRIBUTION} ({@code Gm} against {@code P}), because the
 * original {@code ConfigurationDAO} never stored the order of the gamma process, and with the
 * database the descending tract fires only at t = 0. The effect is huge: configuration 24 of the
 * database never fires, at any duration, while the public scenario 24 gives 92,074 spikes in the
 * soleus over 30 s. See {@code MODEL-NOTES.md}, section 3.
 *
 * <p>This test closes that gap in two ways, because a hash alone is not enough — it was a golden
 * master of hashes that let the regression of 2016 through:
 *
 * <ol>
 * <li><b>A hash</b> of the outputs of each scenario, to catch a change nobody intended.</li>
 * <li><b>Sanity assertions</b> that depend on no reference: no NaN and no infinity, force never
 * negative, no spike outside the simulated window. A new hash is accepted only if the outputs are
 * sane too — without this, the hash of reproducible garbage would stay green.</li>
 * </ol>
 *
 * <p><b>Stated limit:</b> the window is {@value #SHORT_RUN_MS} ms, chosen for its cost in the CI, and
 * several scenarios exercise nothing in it — scenario 42, for example, has a descending command only
 * from 3000 ms on. This test is a net against regressions of configuration and of the initial
 * dynamics, and does <b>not</b> prove that a scenario does what its name says.
 *
 * <p>To print the references: {@code -Dremoto.cenarios.imprimir=true}.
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
    private static final Path OUTPUT_NAMES = Path.of("..", "python", "src", "pyremoto", "output_names.json");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static Stream<Path> cenariosPublicos() throws IOException {
        try (Stream<Path> arquivos = Files.list(SCENARIOS)) {
            return arquivos.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /**
     * Sanity and hash in the same run, on purpose: two parameterized tests would run every scenario
     * twice, and the cost in the CI would double without covering anything more.
     *
     * <p>The sanity is checked <b>before</b> the hash: if the outputs are insane, it does not matter
     * that the hash matches — that is exactly the case in which a reference should never have been
     * accepted.
     */
    @ParameterizedTest
    @MethodSource("cenariosPublicos")
    void cadaCenarioPublicoRodaEBateComAReferencia(Path arquivo) throws Exception {
        String id = arquivo.getFileName().toString().replace(".json", "");
        Recorder r = roda(arquivo);

        assertThat(r.outputs).as("o cenário %s não produziu saída nenhuma", id).isNotEmpty();
        everyOutputHasAnEnglishName(id, r.outputs.keySet());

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
     * {@code legacy-antidromic-stimulation} ha evento em 218,9 ms numa corrida de 40 ms, muito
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

    // ----------------------------------------------------------------- English names

    /**
     * The outputs have English names in the table of pyremoto (issue #199), and an output of the engine
     * that is not there would be the only one a script has to call in Portuguese. Two outputs of a run
     * with the same English name would be worse: one of them could not be read by it.
     */
    private void everyOutputHasAnEnglishName(String id, Set<String> outputs) throws IOException {
        Map<String, String> english = new TreeMap<>();
        for (JsonNode row : mapper.readTree(Files.readAllBytes(OUTPUT_NAMES)).get("outputs")) {
            english.put(row.get("file").asString(), row.get("english").asString());
        }
        Map<String, String> outputOf = new TreeMap<>();
        for (String output : outputs) {
            String file = english.keySet().stream()
                    .filter(name -> named(output, name))
                    .max(Comparator.comparingInt(PublicScenariosTest::fixedPart))
                    .orElse(null);
            assertThat(file).as("%s: the output %s has no English name in %s", id, output, OUTPUT_NAMES).isNotNull();
            String spelled = english.get(file).replaceFirst("<.*", "") + output.substring(fixedPart(file));
            assertThat(outputOf.putIfAbsent(spelled, output))
                    .as("%s: another output with the English name of %s, %s", id, output, spelled).isNull();
        }
    }

    /** Whether an output has this name of the table: the fixed part, and a muscle, a pool or a tract if it asks for one. */
    private static boolean named(String output, String name) {
        int fixed = fixedPart(name);
        if (fixed == name.length()) {
            return output.equals(name);
        }
        return output.startsWith(name.substring(0, fixed)) && output.length() > fixed
                && (name.startsWith("<tract>", fixed) || Character.isUpperCase(output.charAt(fixed)));
    }

    private static int fixedPart(String name) {
        int place = name.indexOf('<');
        return place < 0 ? name.length() : place;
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
