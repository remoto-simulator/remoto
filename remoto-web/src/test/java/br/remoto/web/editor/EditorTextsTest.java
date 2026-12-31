package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyDatabase;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import br.remoto.storage.JsonCodec;
import org.springframework.context.i18n.LocaleContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O editor em português. Os rótulos nascem em inglês, que é como o site antigo os tinha, e são
 * traduzidos ao desenhar a tela ({@link EditorTexts}); aqui se confere que não ficou nada para
 * trás, e que o dicionário não guarda tradução de texto que não existe mais.
 */
class EditorTextsTest {

    /**
     * O que sai igual nos dois idiomas: siglas, nomes próprios dos modelos e as palavras que o
     * português escreve como o inglês. Está aqui para a lista ser conferida, e não suposta.
     */
    private static final Set<String> SAME = Set.of("S", "FR", "FF", "SOL", "MG", "LG", "TA",
            "IN_ext", "IN_flex", "RC", "IaIn", "IbIn", "gII", "Ia", "II", "Ib", "—", "EMG", "ReMoto",
            "ISI", "AM", "Poisson", "Mileusnic", "Prochazka", "Crago", "Hermite-Rodriguez",
            "soma", "linear", "Linear", "Final", "Final [mm]", "Amplitude",
            "Amplitude [nA]", "Musculotendon",
            // the references of the recurrent discharge, the authors and the year (issue #139)
            "Fisher (1978)", "Liu et al. (2020)");

    private static LegacyDatabase db;
    private static LegacyConfig config;
    /** Public scenario C9, whose tract has imported spike trains: their section has rows only there. */
    private static LegacyConfig withTrains;

    @BeforeAll
    static void open() throws Exception {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
        config = db.export(24);
        Scenario c9 = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "legacy-imported-spike-trains.json")), Scenario.class);
        withTrains = LegacyJson.toConfig(c9.legacy());
    }

    @AfterAll
    static void close() {
        db.close();
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void todaTelaEstaEmPortugues() {
        Map<String, String> emIngles = textos(Locale.ENGLISH);
        Map<String, String> emPortugues = textos(Locale.forLanguageTag("pt"));

        List<String> faltando = new ArrayList<>();
        emIngles.forEach((onde, texto) -> {
            String pt = emPortugues.get(onde);
            // "nucleus:type" (TA:Ia, DT:CM_ext) é código de grupo de neurônios, dado e não texto
            if (pt != null && pt.equals(texto) && !SAME.contains(texto.trim()) && temLetras(texto)
                    && !texto.matches("[A-Za-z]+_?[A-Za-z]*:[A-Za-z_]+")) {
                faltando.add(onde + ": " + texto);
            }
        });
        assertThat(faltando).as("textos do editor sem tradução (%d)", faltando.size()).isEmpty();
    }

    /**
     * Elementos neurais é a tela em que todo rótulo de linha e todo título de grupo é escrito pela
     * tela, e não lido do banco: ali não há dado nenhum no texto, só o nome do que se liga. Por
     * isso ela pode ser cobrada inteira, o que o mapa geral não faz com rótulo de linha.
     */
    @Test
    void aTelaDeElementosNeuraisEstaInteiraEmPortugues() {
        List<String> emIngles = rotulosDaTelaDeElementos(Locale.ENGLISH);
        List<String> emPortugues = rotulosDaTelaDeElementos(Locale.forLanguageTag("pt"));

        assertThat(emPortugues).as("a tela mudou de tamanho entre os idiomas").hasSameSizeAs(emIngles);
        List<String> iguais = new ArrayList<>();
        for (int i = 0; i < emIngles.size(); i++) {
            if (emIngles.get(i).equals(emPortugues.get(i)) && temLetras(emIngles.get(i))) {
                iguais.add(emIngles.get(i));
            }
        }
        assertThat(iguais).as("rótulos de Elementos neurais sem tradução (%d)", iguais.size()).isEmpty();
    }

    /**
     * Row labels the screen writes itself, not read from the scenario, follow the language of the
     * page (issue #72, S10 and S27; issue #73, G63): "Simulation" on Duration and Time Step, and
     * the signals of Joint and Proprioceptors, which reached the Portuguese editor in English.
     */
    @Test
    void rowLabelsWrittenByTheScreenAreTranslated() {
        assertThat(rowLabels("start", Locale.forLanguageTag("pt"))).containsExactly("Simulação");
        assertThat(rowLabels("joint", Locale.forLanguageTag("pt"))).contains("Ângulo do tornozelo [deg]")
                .doesNotContain("Ankle angle [deg]");
        assertThat(rowLabels("proprioceptors", Locale.forLanguageTag("pt")))
                .contains("Gama dinâmico [spikes/s]", "Gama estático [spikes/s]")
                .noneMatch(l -> l.startsWith("Gamma"));
        assertThat(rowLabels("start", Locale.ENGLISH)).containsExactly("Simulation");
    }

    private static List<String> rowLabels(String screen, Locale locale) {
        LocaleContextHolder.setLocale(locale);
        LegacyEditor editor = LegacyEditor.open(config, 5000, 0.05);
        List<String> labels = new ArrayList<>();
        for (ScreenView.Section section : editor.view(screen, Map.of()).sections()) {
            section.rows().stream().filter(r -> !r.header()).forEach(r -> labels.add(r.label()));
        }
        return labels;
    }

    /** Os títulos de grupo e os rótulos de linha de Elementos neurais, na ordem da tela. */
    private static List<String> rotulosDaTelaDeElementos(Locale locale) {
        LocaleContextHolder.setLocale(locale);
        LegacyEditor editor = LegacyEditor.open(config, 5000, 0.05);
        List<String> rotulos = new ArrayList<>();
        for (ScreenView.Section section : editor.view("network", Map.of()).sections()) {
            for (ScreenView.Row row : section.rows()) {
                rotulos.add(row.header() ? semNumeroDeGrupo(row.label()) : row.label());
            }
        }
        return rotulos;
    }

    @Test
    void oDicionarioNaoGuardaTextoQueNaoExisteMais() {
        Set<String> usadas = new LinkedHashSet<>();
        for (String texto : textos(Locale.ENGLISH).values()) {
            usadas.add(EditorTexts.key(texto));
            usadas.add(EditorTexts.key(texto.replaceAll(" \\[.*\\]$", "")));       // rótulo sem a unidade
            usadas.add(EditorTexts.key(texto.replaceAll("^Group \\d+: ", "")));    // grupo sem o número
        }
        // os rótulos das linhas das listas, que o mapa acima deixa de fora
        for (String rotulo : rotulosDeLista) {
            usadas.add(EditorTexts.key(rotulo));
            usadas.add(EditorTexts.key(rotulo.replaceAll(" \\[.*\\]$", "")));
        }
        // textos que vêm do dado e não de um rótulo da tela
        usadas.add(EditorTexts.key("Group"));
        usadas.add(EditorTexts.key(ReMoto.excitatory));
        usadas.add(EditorTexts.key(ReMoto.inhibitory));
        // the row label of a modulating signal of no known kind (LegacyScreens.signalPart)
        usadas.add(EditorTexts.key("Signal"));
        // the names of the tracts with the axons of the calibrated profile of the ankle (issue #274)
        WholeCommand.everyName().forEach(name -> usadas.add(EditorTexts.key(name)));
        // the start of the row label of a crosstalk, "EMG of MG" (LegacyScreens.crosstalkItems, issue #111)
        usadas.add(EditorTexts.key("EMG of"));

        List<String> orfas = EditorTexts.of("pt").keySet().stream()
                .filter(k -> !usadas.contains(k)).sorted().toList();
        assertThat(orfas).as("entradas de editor-pt.properties sem texto correspondente").isEmpty();
    }

    /**
     * Os rótulos das linhas das telas em lista, recolhidos pelo lado: eles não entram no mapa que
     * cobra tradução, mas o dicionário pode ter entrada para eles. Preenchido por
     * {@link #textos(Locale)}.
     */
    private static final Set<String> rotulosDeLista = new LinkedHashSet<>();

    /** Todos os textos que o editor mostra, por onde aparecem, num idioma. */
    private static Map<String, String> textos(Locale locale) {
        LocaleContextHolder.setLocale(locale);
        rotulosDeLista.clear();
        Map<String, String> todos = new LinkedHashMap<>();
        LegacyEditor editor = LegacyEditor.open(config, 5000, 0.05);
        for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
            todos.put("menu/" + group.items().get(0).id(), group.title());
            for (LegacyScreens.MenuItem item : group.items()) {
                todos.put("menu/item/" + item.id(), item.title());
                if (!item.available()) {
                    continue;
                }
                for (Map<String, String> selecao : selecoes(editor, item.id())) {
                    recolhe(todos, item.id(), editor.view(item.id(), selecao));
                }
                // what the table of the parameters adds to the screen (issue #225)
                editor.onlyInTheFile(item.id()).ifPresent(v -> recolhe(todos, item.id() + "-file", v));
            }
        }
        // the options of the section of imported spike trains (issue #106), which has a row only
        // for a tract with trains
        recolhe(todos, "input-trains", LegacyEditor.open(withTrains, 1000, 0.05).view("input", Map.of()));
        todos.values().removeIf(v -> v == null || v.isBlank());
        return todos;
    }

    /**
     * A seleção padrão não mostra tudo: um núcleo de interneurônio troca os grupos da tela de
     * sinapses, e os filtros em "all" trazem linhas que "active" esconde.
     */
    private static List<Map<String, String>> selecoes(LegacyEditor editor, String tela) {
        List<Map<String, String>> selecoes = new ArrayList<>();
        selecoes.add(Map.of());
        ScreenView primeira = editor.view(tela, Map.of());
        for (ScreenView.Selector s : primeira.selectors()) {
            Map<String, String> todasAsOpcoes = new LinkedHashMap<>();
            primeira.selectors().forEach(o -> todasAsOpcoes.put(o.name(), ReMoto.ALL));
            for (Field.Option o : s.options()) {
                Map<String, String> com = new LinkedHashMap<>(todasAsOpcoes);
                com.put(s.name(), o.value());
                selecoes.add(com);
            }
        }
        return selecoes;
    }

    private static void recolhe(Map<String, String> todos, String tela, ScreenView view) {
        todos.put(tela + "/title", view.title());
        todos.put(tela + "/intro", view.intro());
        for (int i = 0; i < view.notes().size(); i++) {
            todos.put(tela + "/note/" + i, view.notes().get(i));
        }
        for (ScreenView.Selector s : view.selectors()) {
            todos.put(tela + "/sel/" + s.name(), s.label());
            s.options().forEach(o -> todos.put(tela + "/sel/" + s.name() + "/" + o.value(), o.label()));
        }
        int secao = -1;
        for (ScreenView.Section section : view.sections()) {
            secao++;
            if (section.title() != null) {
                todos.put(tela + "/part/" + section.title().hashCode(), section.title());
            }
            if (section.rowHeader() != null) {
                todos.put(tela + "/rowHeader/" + section.rowHeader().hashCode(), section.rowHeader());
            }
            section.headers().forEach(h -> todos.put(tela + "/col/" + h.hashCode(), h));
            int grupo = 0;
            int linha = 0;
            for (ScreenView.Row row : section.rows()) {
                if (row.header()) {
                    // A chave era o hashCode do título inteiro, e o título carrega a numeração
                    // ("Group 1: ", "Grupo 1: "), que é traduzida: a chave do inglês nunca era a
                    // do português, os dois nunca eram comparados, e um grupo sem tradução passava
                    // em silêncio. Agora a chave é posicional e o número sai fora dela.
                    todos.put(tela + "/group/" + secao + "/" + grupo++, semNumeroDeGrupo(row.label()));
                } else if (section.layout() == ScreenView.Layout.LIST) {
                    // O rótulo da linha de uma lista fica fora do mapa que cobra tradução, e isso
                    // é decisão, não esquecimento: cobrar todos sinaliza 63 rótulos em sete telas,
                    // e 29 deles são a coluna DESCRIPTION do banco antigo ("Motoneuron soma
                    // absolute refractory period [ms]"), com os demais sendo código de parâmetro
                    // ("gNaM-FF") ou par de núcleos ("TA → IN_flex"). São dado, não texto de tela.
                    // Onde a tela escreve o rótulo ela é cobrada por rotulosDaTelaDeElementos.
                    // Aqui o rótulo entra só para o teste das órfãs saber que a entrada do
                    // dicionário tem dono.
                    rotulosDeLista.add(row.label());
                    linha++;
                }
                if (section.layout() == ScreenView.Layout.MATRIX && !row.header()) {
                    todos.put(tela + "/param/" + row.label().hashCode(), row.label());
                }
                row.cells().stream().filter(c -> c.kind() == Field.Kind.CHOICE)
                        // the property goes in the key: two fields of a screen can share a code ("none")
                        .forEach(c -> c.options().forEach(o -> todos.put(tela + "/opt/"
                                + c.name().replaceAll(".*\\.", "") + "/" + o.value(), o.label())));
            }
        }
    }

    /**
     * O título de grupo sem a numeração que a tela põe na frente dele ("Group 1: ", "Grupo 1: ").
     * A palavra é a do idioma corrente, a mesma que {@code LegacyScreen} usa para montá-la.
     */
    private static String semNumeroDeGrupo(String label) {
        return label.replaceFirst("^" + Pattern.quote(EditorTexts.t("Group")) + " \\d+: ", "");
    }

    private static boolean temLetras(String texto) {
        return texto.chars().anyMatch(Character::isLetter) && texto.replaceAll("[^A-Za-z]", "").length() > 2;
    }
}
