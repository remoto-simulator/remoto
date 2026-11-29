package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Salvar sem digitar nada não pode mudar o cenário.
 *
 * <p>O editor grava a configuração inteira a cada salvamento: {@code LegacyEditor.save()} devolve
 * toda a {@code Configuration} e {@code LegacyJson.toMap} reescreve todas as tabelas. Então
 * salvar <b>uma</b> tela reescreve o cenário <b>todo</b>, incluindo o que a pessoa nunca abriu. Se
 * o ciclo carregar → salvar não for identidade, o editor muda valores que ninguém digitou — e
 * responde "Salvo.".
 *
 * <p>Este teste mede isso diretamente: abre cada cenário público, salva sem aplicar formulário
 * nenhum e compara tabela por tabela. Qualquer diferença é algo que o editor escreve por conta
 * própria.
 *
 * <p>Para ver as diferenças de todos os cenários: {@code -Dremoto.save.imprimir=true}.
 */
class IdleSaveTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    /**
     * A data de modificação da configuração, única coisa que um salvamento sem digitação muda.
     *
     * <p>Medido nos 45 cenários públicos: exatamente uma diferença em cada um, sempre esta. O
     * levantamento original descrevia o defeito como "o save escreve o que ninguém digitou", o que
     * sugeria valores de modelagem; a medição mostrou que é um carimbo de data, e que o "Salvo."
     * é verdade — o editor salvou mesmo, com carimbo novo. O que sobra de útil é este invariante:
     * se algum dia o salvamento passar a reescrever parâmetro, o teste falha.
     */
    private static final String CARIMBO = "DT_CONFIGURATION";

    static Stream<Path> cenarios() throws IOException {
        try (Stream<Path> arquivos = Files.list(SCENARIOS)) {
            return arquivos.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    @ParameterizedTest
    @MethodSource("cenarios")
    void salvarSemDigitarNadaNaoMudaOCenario(Path arquivo) {
        String id = arquivo.getFileName().toString().replace(".json", "");
        Scenario antes = new JsonCodec().read(arquivo, Scenario.class);

        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(antes.legacy()),
                antes.durationMs(), antes.stepMs());
        LegacyEditor.Saved salvo = editor.save();
        Map<String, Object> depois = LegacyJson.toMap(salvo.config());

        List<String> diferencas = diferencas(antes.legacy(), depois);

        if (Boolean.getBoolean("remoto.save.imprimir")) {
            System.out.printf("%-46s %d diferença(s)%n", id, diferencas.size());
            diferencas.stream().limit(6).forEach(d -> System.out.println("      " + d));
            return;
        }

        assertThat(diferencas)
                .as("salvar sem digitar nada mudou algo além do carimbo de data no cenário %s: o "
                        + "editor passou a reescrever valor que ninguém digitou", id)
                .isEmpty();
        assertThat(salvo.durationMs()).as("duração de %s", id).isEqualTo(antes.durationMs());
        assertThat(salvo.stepMs()).as("passo de %s", id).isEqualTo(antes.stepMs());
    }

    @Test
    void oCicloEhIdentidadeNaDuracaoEnoPasso() throws IOException {
        Path arquivo = SCENARIOS.resolve("remoto-17-default-soleus-contraction.json");
        Scenario antes = new JsonCodec().read(arquivo, Scenario.class);

        LegacyEditor.Saved salvo = LegacyEditor.open(LegacyJson.toConfig(antes.legacy()),
                antes.durationMs(), antes.stepMs()).save();

        assertThat(salvo.durationMs()).isEqualTo(antes.durationMs());
        assertThat(salvo.stepMs()).isEqualTo(antes.stepMs());
    }

    // ----------------------------------------------------------------- comparação

    @SuppressWarnings("unchecked")
    private static List<String> diferencas(Map<String, Object> antes, Map<String, Object> depois) {
        List<String> saida = new ArrayList<>();
        Map<String, Object> a = (Map<String, Object>) antes.get("tables");
        Map<String, Object> b = (Map<String, Object>) depois.get("tables");
        if (a == null || b == null) {
            saida.add("uma das configurações não tem tabelas");
            return saida;
        }

        for (String nome : new java.util.TreeSet<>(a.keySet())) {
            if (!b.containsKey(nome)) {
                saida.add(nome + ": tabela desaparece ao salvar");
            }
        }
        for (String nome : new java.util.TreeSet<>(b.keySet())) {
            if (!a.containsKey(nome)) {
                saida.add(nome + ": tabela aparece ao salvar");
            }
        }

        for (String nome : new java.util.TreeSet<>(a.keySet())) {
            if (!b.containsKey(nome)) {
                continue;
            }
            Map<String, Object> ta = (Map<String, Object>) a.get(nome);
            Map<String, Object> tb = (Map<String, Object>) b.get(nome);
            List<List<Object>> ra = (List<List<Object>>) ta.get("rows");
            List<List<Object>> rb = (List<List<Object>>) tb.get("rows");
            List<String> colunas = (List<String>) ta.get("columns");
            if (ra == null || rb == null) {
                continue;
            }
            if (ra.size() != rb.size()) {
                saida.add("%s: %d linhas antes, %d depois".formatted(nome, ra.size(), rb.size()));
                continue;
            }
            for (int i = 0; i < ra.size() && saida.size() < 40; i++) {
                List<Object> la = ra.get(i);
                List<Object> lb = rb.get(i);
                for (int j = 0; j < Math.min(la.size(), lb.size()); j++) {
                    String nomeColuna = colunas != null && j < colunas.size() ? colunas.get(j) : "";
                    if (CARIMBO.equals(nomeColuna)) {
                        continue;   // a data de modificação muda a cada salvamento, e isso é o esperado
                    }
                    if (!igual(la.get(j), lb.get(j))) {
                        String coluna = colunas != null && j < colunas.size() ? colunas.get(j) : "col" + j;
                        saida.add("%s linha %d, %s: %s -> %s".formatted(nome, i, coluna, la.get(j), lb.get(j)));
                    }
                }
            }
        }
        return saida;
    }

    /** 200 e 200.0 são o mesmo valor: o JSON guarda os dois jeitos. */
    private static boolean igual(Object a, Object b) {
        if (a instanceof Number x && b instanceof Number y) {
            return x.doubleValue() == y.doubleValue();
        }
        return java.util.Objects.equals(a, b);
    }
}
