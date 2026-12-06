package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os temas da lista de cenários públicos só servem se acompanharem os cenários: um cenário novo
 * sem tema cairia no grupo "outros", e um id escrito errado na classificação nunca casaria com
 * cenário nenhum. Os dois testes abaixo falham em cada um desses casos.
 */
class ScenarioGroupsTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private static Set<String> publicIds() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - ".json".length()))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        }
    }

    @Test
    void todoCenarioPublicoTemTema() throws IOException {
        List<String> semTema = publicIds().stream()
                .filter(id -> ScenarioGroups.UNCLASSIFIED.equals(ScenarioGroups.themeOf(id)))
                .sorted()
                .toList();

        assertThat(semTema).as("cenários públicos sem tema no ScenarioGroups").isEmpty();
    }

    @Test
    void todoTemaApontaParaUmCenarioQueExiste() throws IOException {
        Set<String> existem = publicIds();
        List<String> fantasmas = ScenarioGroups.classified().stream()
                .filter(id -> !existem.contains(id))
                .sorted()
                .toList();

        assertThat(fantasmas).as("ids classificados que não existem em scenarios/").isEmpty();
    }

    /**
     * Os grupos saem na ordem declarada, os de ensino depois dos temas, nenhum vazio, e nenhum cenário se
     * perde pelo caminho: cada um está em exatamente um tema, e os de uma disciplina também no
     * grupo de ensino.
     */
    @Test
    void osGruposReunemTodosOsCenarios() {
        List<Scenario> cenarios = List.of(cenario("projectfr-h-reflex-m-wave"),
                cenario("remoto-17-default-soleus-contraction"), cenario("aidp-force-task-s0"),
                cenario("modelo-completo"));

        List<ScenarioGroups.Group> grupos = ScenarioGroups.of(cenarios);

        assertThat(grupos).extracting(ScenarioGroups.Group::key)
                .containsExactly("contraction", "reflexes", "demyelination", "complete", "teaching");
        assertThat(grupos).extracting(ScenarioGroups.Group::label)
                .as("each label starts with the fixed letter of its group, even with groups missing")
                .satisfiesExactly(l -> assertThat(l).startsWith("A. "), l -> assertThat(l).startsWith("B. "),
                        l -> assertThat(l).startsWith("G. "), l -> assertThat(l).startsWith("H. "),
                        l -> assertThat(l).startsWith("I. "));
        assertThat(grupos).allSatisfy(g -> {
            assertThat(g.scenarios()).as("grupo %s", g.key()).isNotEmpty();
            assertThat(g.label()).as("rótulo de %s", g.key()).isNotBlank().doesNotContain("scenarios.group");
            assertThat(g.purpose()).as("propósito de %s", g.key()).isNotBlank().doesNotContain("scenarios.group")
                    .isNotEqualTo(g.label());
        });
        assertThat(grupos.stream().filter(g -> !g.key().equals(ScenarioGroups.TEACHING))
                .mapToLong(g -> g.scenarios().size()).sum())
                .as("cada cenário em exatamente um tema").isEqualTo(cenarios.size());
        assertThat(grupos.get(grupos.size() - 1).scenarios()).extracting(Scenario::id)
                .as("os de ensino na ordem das tarefas, e não na do catálogo")
                .containsExactly("remoto-17-default-soleus-contraction", "projectfr-h-reflex-m-wave");
    }

    /**
     * Os cenários de ensino (issue #23) são os quatro do trabalho da IA880, na ordem das tarefas, e
     * cada um continua no seu tema. Uma falha diz qual saiu do grupo, ou mudou de ordem.
     */
    @Test
    void osCenariosDeEnsinoSaoOsDaIa880() throws IOException {
        List<String> tarefas = List.of("demo-2-ramp-mg", "remoto-17-default-soleus-contraction",
                "projectfr-h-reflex-m-wave", "ia880-h-reflex-conditioning");
        List<Scenario> todos = publicIds().stream().sorted().map(ScenarioGroupsTest::cenario).toList();

        List<ScenarioGroups.Group> grupos = ScenarioGroups.of(todos);

        ScenarioGroups.Group ensino = grupos.stream().filter(g -> g.key().equals(ScenarioGroups.TEACHING))
                .findFirst().orElseThrow();
        assertThat(ensino.scenarios()).extracting(Scenario::id).containsExactlyElementsOf(tarefas);
        for (String id : tarefas) {
            assertThat(ScenarioGroups.themeOf(id)).as("o tema de %s", id).isNotEqualTo(ScenarioGroups.UNCLASSIFIED);
            assertThat(ScenarioGroups.groupOf(id, "teaching")).as("o Editar no grupo de ensino").isEqualTo("teaching");
            assertThat(ScenarioGroups.groupOf(id, null)).as("o Editar sem grupo").isEqualTo(ScenarioGroups.themeOf(id));
        }
        assertThat(ScenarioGroups.groupOf("modelo-completo", "teaching"))
                .as("um grupo pedido em que o cenário não está não vale").isEqualTo("complete");
    }

    /**
     * Dentro de cada grupo, os cenários vão em ordem alfabética do título que a página mostra, pela
     * ordem do idioma (pedido de 01/12/2026). Conferido com os títulos em português de verdade, já
     * com a maiúscula da exibição. Uma falha diz o grupo fora de ordem.
     */
    @Test
    void dentroDeCadaGrupoOsCenariosVaoEmOrdemAlfabeticaDoTitulo() throws IOException {
        java.util.Locale antes = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            java.util.Locale pt = java.util.Locale.forLanguageTag("pt-BR");
            org.springframework.context.i18n.LocaleContextHolder.setLocale(pt);
            java.util.Properties textos = ScenarioTexts.load("pt");
            java.util.function.Function<Scenario, String> titulo =
                    s -> ScenarioTexts.capitalized(textos.getProperty(s.id() + ".name", s.id()));
            java.text.Collator ordem = java.text.Collator.getInstance(pt);
            ordem.setStrength(java.text.Collator.SECONDARY);
            List<Scenario> todos = publicIds().stream().map(ScenarioGroupsTest::cenario).toList();

            List<ScenarioGroups.Group> grupos = ScenarioGroups.of(todos, titulo);

            assertThat(grupos).isNotEmpty().allSatisfy(g -> {
                List<String> titulos = g.scenarios().stream().map(titulo).toList();
                assertThat(titulos).as("grupo %s", g.key()).isSortedAccordingTo(ordem);
            });
            assertThat(grupos).extracting(ScenarioGroups.Group::key)
                    .as("the groups by scientific relevance, teaching after the themes (request of 06/12/2026)")
                    .containsExactly("contraction", "reflexes", "command", "recurrent", "proprioception",
                            "posture", "demyelination", "complete", "teaching");
            assertThat(grupos.stream().map(ScenarioGroups.Group::label).toList())
                    .as("lettered A to I, in the order they are shown")
                    .containsExactly("A. Contração e recrutamento", "B. Reflexos e estimulação do nervo",
                            "C. Comando descendente e identificação", "D. Inibição recorrente",
                            "E. Proprioceptores e tarefa de posição", "F. Postura e biomecânica",
                            "G. Doenças desmielinizantes", "H. Modelo completo", "I. Cenários de ensino");
            assertThat(grupos.stream().filter(g -> g.key().equals(ScenarioGroups.TEACHING)).findFirst()
                    .orElseThrow().scenarios().stream().map(titulo).toList())
                    .as("os de ensino também, e não mais na ordem das tarefas")
                    .containsExactly("Ativação em rampa do gastrocnêmio medial",
                            "Contração do sóleo",
                            "Curva do reflexo H e da onda M",
                            "Reflexo H condicionado (inibição recíproca)");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(antes);
        }
    }

    private static Scenario cenario(String id) {
        return new Scenario(id, id, "", Scenario.CURRENT_SCHEMA_VERSION, 1, 100, 0.05, null, null);
    }
}
