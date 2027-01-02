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
        List<Scenario> cenarios = List.of(cenario("h-reflex-m-wave"),
                cenario("legacy-soleus-contraction"), cenario("legacy-force-task"),
                cenario("legacy-full-model"));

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
                .containsExactly("legacy-soleus-contraction",
                        "h-reflex-m-wave",
                        "legacy-force-task");
    }

    /**
     * Os cenários de ensino (issue #23) são os quatro do trabalho da IA880 e os das tarefas 5 a 7 do
     * roteiro (issue #113), na ordem das tarefas, e cada um continua no seu tema. Uma falha diz qual
     * saiu do grupo, ou mudou de ordem.
     */
    @Test
    void osCenariosDeEnsinoSaoOsDasTarefas() throws IOException {
        List<String> tarefas = List.of("legacy-current-ramp-mg", "legacy-soleus-contraction",
                "h-reflex-m-wave", "legacy-h-reflex-conditioned",
                "m-wave-supramaximal", "m-wave-motoneuron-loss",
                "legacy-clonus-healthy-gain", "legacy-clonus",
                "h-reflex-spasticity", "legacy-force-task", "legacy-force-task-demyelinated", "legacy-force-task-conduction-block");
        List<Scenario> todos = publicIds().stream().sorted().map(ScenarioGroupsTest::cenario).toList();

        List<ScenarioGroups.Group> grupos = ScenarioGroups.of(todos);

        ScenarioGroups.Group ensino = grupos.stream().filter(g -> g.key().equals(ScenarioGroups.TEACHING))
                .findFirst().orElseThrow();
        assertThat(ensino.scenarios()).extracting(Scenario::id).containsExactlyElementsOf(tarefas);
        for (String id : tarefas) {
            assertThat(ScenarioGroups.themeOf(id)).as("o tema de %s", id).isNotEqualTo(ScenarioGroups.UNCLASSIFIED);
        }
        // the list splits the group by the tasks of the guide: a scenario can be in more than one
        List<ScenarioGroups.Task> partes = ScenarioGroups.tasks(todos);
        assertThat(partes).as("uma parte para cada tarefa").hasSize(7);
        assertThat(partes).allSatisfy(t -> {
            assertThat(t.label()).isNotBlank().doesNotContain("scenarios.task");
            assertThat(t.scenarios()).as(t.label()).isNotEmpty();
        });
        assertThat(partes.stream().flatMap(t -> t.scenarios().stream()).map(Scenario::id).distinct())
                .as("as tarefas têm os cenários do grupo, e nenhum outro").containsExactlyInAnyOrderElementsOf(tarefas);
    }

    /**
     * Every public scenario has a code, the codes are unique, and inside each theme they run from 1
     * with no gap but the codes of the scenarios that left, which nobody else takes (requests of
     * 06/12/2026 and issue #195). A failure names the code out of place.
     */
    @Test
    void everyPublicScenarioHasAFixedCode() throws IOException {
        Set<String> ids = publicIds();
        assertThat(ids).allSatisfy(id -> assertThat(ScenarioGroups.codeOf(id)).as("code of %s", id)
                .matches("[A-H][1-9][0-9]*"));
        java.util.Map<String, String> codes = ScenarioGroups.codes();
        assertThat(java.util.Set.copyOf(codes.values())).as("codes are unique").hasSize(codes.size());
        java.util.Map<Character, List<Integer>> byLetter = new java.util.TreeMap<>();
        Set<String> former = br.remoto.storage.scenario.FormerScenarios.codes();
        assertThat(codes.values()).as("the code of a scenario that left is not given again").doesNotContainAnyElementsOf(former);
        java.util.stream.Stream.concat(codes.values().stream(), former.stream())
                .forEach(c -> byLetter.computeIfAbsent(c.charAt(0), k -> new java.util.ArrayList<>())
                        .add(Integer.parseInt(c.substring(1))));
        byLetter.forEach((letter, numbers) -> assertThat(numbers.stream().sorted().toList()).as("numbers of %s", letter)
                .isEqualTo(java.util.stream.IntStream.rangeClosed(1, numbers.size()).boxed().toList()));
        assertThat(ScenarioGroups.codeOf("maximal-contraction-triceps"))
                .as("A30 to A40 left, and A41 is still A41").isEqualTo("A41");
        assertThat(ScenarioGroups.codeOf("ankle-perturbations")).isEqualTo("E18");
        assertThat(ScenarioGroups.codeOf("legacy-soleus-contraction")).isEqualTo("A1");
        assertThat(ScenarioGroups.codeOf("legacy-h-reflex-m-wave")).isEqualTo("B1");
        assertThat(ScenarioGroups.codeOf("legacy-command-20-hz-modulated")).isEqualTo("C1");
        assertThat(ScenarioGroups.codeOf("legacy-full-model")).isEqualTo("H1");
    }

    private static final br.remoto.storage.scenario.PublicScenarioCatalog CATALOG =
            new br.remoto.storage.scenario.PublicScenarioCatalog(
                    new br.remoto.storage.DataLayout(Path.of("target"), SCENARIOS), new br.remoto.storage.JsonCodec());

    /** The calibrated clones of the folder, by the id of each, with the scenario each is written from. */
    private static java.util.Map<String, String> calibratedFrom() {
        return CATALOG.calibratedFrom();
    }

    /**
     * "Open an example" is the first result a visitor sees. It was a legacy scenario, in which the H
     * reflex needs more current than the M wave, the opposite of most people (issue #180). A failure
     * means the default went back to one, or that the two places that declare it differ.
     */
    @Test
    void theDefaultExampleIsACalibratedScenario() throws Exception {
        var yaml = new org.springframework.beans.factory.config.YamlPropertiesFactoryBean();
        yaml.setResources(new org.springframework.core.io.FileSystemResource("src/main/resources/application.yml"));
        String example = String.valueOf(yaml.getObject().get("remoto.example.scenario-id"));

        assertThat(calibratedFrom()).as("the scenario of the example, %s, is calibrated", example).containsKey(example);
        assertThat(Files.readString(Path.of("src/main/java/br/remoto/web/sim/ExampleRun.java")))
                .as("the default of the class is the one of application.yml")
                .contains("${remoto.example.scenario-id:" + example + "}");
    }

    /** The id of the public scenario with this code. */
    private static String idOf(String code) {
        return ScenarioGroups.codes().entrySet().stream().filter(e -> e.getValue().equals(code))
                .map(java.util.Map.Entry::getKey).findFirst().orElseThrow();
    }

    /**
     * A scenario that is not legacy has its list of changes in scenarios/calibrated/ (issue #169), and so
     * have the three of the teaching tasks since issue #194. Every list names a public scenario as its
     * clone and a legacy one as its original. A failure names the scenario out of place.
     */
    @Test
    void theScenariosThatAreNotLegacyHaveAListOfChanges() throws IOException {
        Set<String> ids = publicIds();
        java.util.Map<String, String> from = calibratedFrom();

        assertThat(ids.stream().filter(id -> !id.startsWith("legacy-")).sorted().toList())
                .as("the public scenarios that are not legacy, each with its list of changes")
                .isEqualTo(from.keySet().stream().sorted().toList());
        assertThat(from).allSatisfy((clone, original) -> {
            assertThat(ids).as("the clone %s", clone).contains(clone);
            assertThat(ids).as("the original of %s", clone).contains(original);
            assertThat(original).as("the original of %s", clone).startsWith("legacy-");
        });
    }

    /**
     * Inside each theme come the main scenarios, the variants and the other experiments on the model (issue
     * #189) and the rest in "Legacy", each part in the order of the codes (issue #169); the teaching group keeps the order of the tasks, with
     * no subdivision. The counts are those after issue #194 withdrew eight, on 01/01/2027: a new
     * scenario changes them. B15, B16 and B17 have calibrated parameters, and are not in "Legacy" (issue #193);
     * B11 keeps published values to compare, and is there (issue #194).
     */
    @Test
    void inEachThemeTheCalibratedOnesComeFirstAndTheOthersAreLegacy() throws IOException {
        List<Scenario> todos = publicIds().stream().sorted().map(ScenarioGroupsTest::cenario).toList();

        var layers = CATALOG.layers();
        List<ScenarioGroups.Group> grupos = ScenarioGroups.of(todos, Scenario::id, layers);

        java.util.Map<String, String> partes = new java.util.LinkedHashMap<>();
        for (ScenarioGroups.Group g : grupos) {
            partes.put(g.key(), g.scenarios().size() + "/" + g.variants().size() + "/" + g.others().size() + "/" + g.legacy().size());
            if (g.key().equals(ScenarioGroups.TEACHING)) {
                continue;
            }
            assertThat(g.scenarios()).as("main in %s", g.key()).extracting(Scenario::id).isSubsetOf(layers.main());
            assertThat(g.variants()).as("variants in %s", g.key()).extracting(Scenario::id).isSubsetOf(layers.variants().keySet());
            assertThat(g.others()).as("others in %s", g.key()).extracting(Scenario::id).isSubsetOf(layers.others().keySet());
            assertThat(g.onlyLegacy()).as("only legacy ones in %s", g.key()).isEqualTo(g.all().size() == g.legacy().size());
            assertThat(g.legacy()).as("legacy in %s", g.key())
                    .allSatisfy(s -> assertThat(br.remoto.storage.scenario.PublicScenarioCatalog.isCalibrated(s.id())).as(s.id()).isFalse());
            List<Integer> cima = g.scenarios().stream().map(s -> number(s.id())).toList();
            List<Integer> variantes = g.variants().stream().map(s -> number(s.id())).toList();
            List<Integer> outros = g.others().stream().map(s -> number(s.id())).toList();
            List<Integer> legados = g.legacy().stream().map(s -> number(s.id())).toList();
            assertThat(cima).as("the main ones of %s in the order of the codes", g.key()).isSorted();
            assertThat(variantes).as("the variants of %s in the order of the codes", g.key()).isSorted();
            assertThat(outros).as("the others of %s in the order of the codes", g.key()).isSorted();
            assertThat(legados).as("the legacy ones of %s in the order of the codes", g.key()).isSorted();
        }
        assertThat(partes).as("main/variants/others/legacy in each group").containsExactly(
                java.util.Map.entry("contraction", "8/2/1/13"), java.util.Map.entry("reflexes", "4/2/0/11"),
                java.util.Map.entry("command", "0/0/0/9"), java.util.Map.entry("recurrent", "0/0/0/4"),
                java.util.Map.entry("proprioception", "0/0/1/10"), java.util.Map.entry("posture", "0/0/0/3"),
                java.util.Map.entry("demyelination", "0/1/0/12"), java.util.Map.entry("complete", "0/0/0/1"),
                java.util.Map.entry(ScenarioGroups.TEACHING, "12/0/0/0"));
        assertThat(ScenarioGroups.main(todos, layers)).as("the group before the themes, in the order of its list")
                .extracting(Scenario::id).containsExactlyElementsOf(layers.main());
        assertThat(grupos.get(0).scenarios()).extracting(s -> ScenarioGroups.codeOf(s.id())).startsWith("A16", "A17");
        assertThat(grupos.get(0).legacy()).extracting(s -> ScenarioGroups.codeOf(s.id())).startsWith("A1", "A2");
    }

    /** "Calibrated versions: B12, B13, ..." on the card of B1, in the order of the codes. */
    @Test
    void eachOriginalNamesItsCalibratedVersions() {
        java.util.Map<String, List<String>> versions = ScenarioGroups.calibratedVersions(calibratedFrom());

        assertThat(versions.get(idOf("A7"))).extracting(ScenarioGroups::codeOf).containsExactly("A23");
        assertThat(versions).as("its clone left (issue #195)").doesNotContainKey(idOf("A1"));
        assertThat(versions.get(idOf("B1"))).extracting(ScenarioGroups::codeOf).as("B11 is kept to compare (issue #194)")
                .containsExactly("B12", "B13", "B14", "B15", "B16", "B17");
        assertThat(versions.get(idOf("E8"))).as("a clone with the profile of the ankle (issue #170)")
                .extracting(ScenarioGroups::codeOf).containsExactly("E18");
        assertThat(versions.get(idOf("G4"))).extracting(ScenarioGroups::codeOf).containsExactly("G13");
        assertThat(versions).as("a scenario with no clone").doesNotContainKey(idOf("C1"));
        assertThat(PageController.legacy(idOf("B1"), calibratedFrom())).as("the results of a run of B1")
                .isEqualTo("B12, B13, B14, B15, B16, B17");
        assertThat(PageController.legacy(idOf("C1"), calibratedFrom())).as("legacy, with no clone").isEmpty();
        assertThat(PageController.legacy(idOf("A16"), calibratedFrom())).as("calibrated").isNull();
        assertThat(PageController.legacy(idOf("B16"), calibratedFrom())).as("calibrated, of a teaching task").isNull();
    }

    private static int number(String id) {
        return Integer.parseInt(ScenarioGroups.codeOf(id).substring(1));
    }

    /**
     * Inside each theme, the scenarios go in the order of their codes, the same in every language,
     * the calibrated ones first; the teaching group keeps the order of the tasks. Checked with the
     * real Portuguese titles.
     */
    @Test
    void dentroDeCadaGrupoOsCenariosVaoNaOrdemDosCodigos() throws IOException {
        java.util.Locale antes = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            java.util.Locale pt = java.util.Locale.forLanguageTag("pt-BR");
            org.springframework.context.i18n.LocaleContextHolder.setLocale(pt);
            java.util.Properties textos = ScenarioTexts.load("pt");
            java.util.function.Function<Scenario, String> titulo =
                    s -> ScenarioTexts.capitalized(textos.getProperty(s.id() + ".name", s.id()));
            List<Scenario> todos = publicIds().stream().map(ScenarioGroupsTest::cenario).toList();

            List<ScenarioGroups.Group> grupos = ScenarioGroups.of(todos, titulo, CATALOG.layers());

            assertThat(grupos).isNotEmpty().filteredOn(g -> !g.key().equals(ScenarioGroups.TEACHING))
                    .allSatisfy(g -> {
                        List<String> codigos = g.all().stream().map(s -> ScenarioGroups.codeOf(s.id())).sorted(
                                java.util.Comparator.comparingInt(c -> Integer.parseInt(c.substring(1)))).toList();
                        String letra = ScenarioGroups.letterOf(g.key());
                        Set<String> former = br.remoto.storage.scenario.FormerScenarios.codes();
                        assertThat(codigos).as("grupo %s", g.key()).isEqualTo(java.util.stream.IntStream.iterate(1, n -> n + 1)
                                .mapToObj(n -> letra + n).filter(c -> !former.contains(c)).limit(codigos.size()).toList());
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
                    .as("the teaching ones in the order of the tasks")
                    .containsExactly("Ativação em rampa do gastrocnêmio medial",
                            "Contração do sóleo",
                            "Reflexo H e onda M do sóleo",
                            "Reflexo H condicionado (inibição recíproca)",
                            "Onda M supramáxima, saudável",
                            "Onda M supramáxima após perda de motoneurônios",
                            "Teste do clônus do tornozelo, ganho saudável",
                            "Clônus do tornozelo",
                            "Curva do reflexo H e da onda M, ganho Ia dobrado (modelo de espasticidade)",
                            "Tarefa de força (S0, saudável)",
                            "Tarefa de força (S1, desmielinizado)",
                            "Tarefa de força (S2, desmielinizado com bloqueio de condução)");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(antes);
        }
    }

    private static Scenario cenario(String id) {
        return new Scenario(id, id, "", Scenario.CURRENT_SCHEMA_VERSION, 1, 100, 0.05, null, null);
    }
}
