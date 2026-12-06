package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dois mecanismos do modelo valem zero em todos os 45 cenários públicos, e por isso nenhum deles
 * é exercitado de ponta a ponta por nada:
 *
 * <ul>
 * <li>{@code gammaCa} — o nível de neuromodulação, que liga a corrente persistente de entrada
 * (PIC) no dendrito. É ele que produz a biestabilidade que o MyoGen demonstra, e é o que
 * Elias et al. 2012 e 2013 exigem. O modelo de membrana tem cobertura de unidade (0, 0,2, 0,5 e
 * 1), mas nenhum cenário público o liga.
 * Since 2026-12-05 one does: {@code bistability-spasticity}, with gammaCa = 0.3 and the
 * continuous-kinetics membrane (issue #17).</li>
 * <li>{@code axonVelocitySTD} — a dispersão da velocidade de condução. Além de valer zero nos 45,
 * <b>não é editável na interface</b>: existe no modelo e não há como chegar nele pelo editor.</li>
 * </ul>
 *
 * <p>Estes testes não dizem que os valores dos cenários estão errados. Dizem que os dois
 * mecanismos <b>estão ligados ao motor</b> e mudam o que ele calcula — o que, enquanto nenhum
 * cenário público os exercitar, nada mais garante.
 */
class InertMechanismsTest {

    private static final double DURACAO_MS = 100;

    private static LegacyDatabase db;

    @BeforeAll
    static void open() {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
    }

    @AfterAll
    static void close() {
        db.close();
    }

    @Test
    void aNeuromodulacaoMudaOQueOMotorCalcula() throws Exception {
        Scenario base = cenario();

        Recorder sem = roda(base);
        Recorder com = roda(comMiscellaneous(base, "gammaCa", 0.3));

        assertThat(sem.outputs).isNotEmpty();
        assertThat(com.sha256())
                .as("gammaCa = 0,3 tem de mudar o resultado: se não muda, a corrente persistente "
                        + "não está ligada ao motor por este caminho")
                .isNotEqualTo(sem.sha256());
    }

    @Test
    void aDispersaoDeVelocidadeMudaOQueOMotorCalcula() throws Exception {
        Scenario base = cenario();

        Recorder sem = roda(base);
        Recorder com = roda(comMiscellaneous(base, "axonVelocitySTD", 0.05));

        assertThat(sem.outputs).isNotEmpty();
        assertThat(com.sha256())
                .as("axonVelocitySTD = 0,05 (coeficiente de variação, não m/s) tem de mudar o "
                        + "resultado: é a dispersão da velocidade de condução")
                .isNotEqualTo(sem.sha256());
    }

    @Test
    void osCenariosPublicosDeixamOsDoisEmZero() {
        Scenario base = cenario();

        assertThat(miscellaneous(base, "gammaCa")).isZero();
        assertThat(miscellaneous(base, "axonVelocitySTD")).isZero();
    }

    // ----------------------------------------------------------------- apoio

    private static Scenario cenario() {
        return db.exportScenario(17).withDuration(DURACAO_MS);
    }

    private static Recorder roda(Scenario scenario) {
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    private static double miscellaneous(Scenario scenario, String propriedade) {
        List<String> colunas = colunas(scenario);
        for (List<Object> linha : linhas(scenario)) {
            if (propriedade.equals(linha.get(colunas.indexOf("PROPERTY")))) {
                return ((Number) linha.get(colunas.indexOf("VALUE"))).doubleValue();
            }
        }
        throw new IllegalStateException("não achei " + propriedade + " em MISCELLANEOUS");
    }

    /** O mesmo cenário com uma propriedade de MISCELLANEOUS trocada. */
    @SuppressWarnings("unchecked")
    private static Scenario comMiscellaneous(Scenario base, String propriedade, double valor) {
        List<String> colunas = colunas(base);
        int iPropriedade = colunas.indexOf("PROPERTY");
        int iValor = colunas.indexOf("VALUE");

        List<List<Object>> novas = new ArrayList<>();
        boolean achou = false;
        for (List<Object> linha : linhas(base)) {
            List<Object> copia = new ArrayList<>(linha);
            if (propriedade.equals(copia.get(iPropriedade))) {
                copia.set(iValor, valor);
                achou = true;
            }
            novas.add(copia);
        }
        if (!achou) {
            throw new IllegalStateException("não achei " + propriedade + " em MISCELLANEOUS");
        }

        Map<String, Object> legacy = new LinkedHashMap<>(base.legacy());
        Map<String, Object> tabelas = new LinkedHashMap<>((Map<String, Object>) legacy.get("tables"));
        Map<String, Object> misc = new LinkedHashMap<>((Map<String, Object>) tabelas.get("MISCELLANEOUS"));
        misc.put("rows", novas);
        tabelas.put("MISCELLANEOUS", misc);
        legacy.put("tables", tabelas);

        return new Scenario(base.id(), base.name(), base.description(), base.schemaVersion(),
                base.seed(), base.durationMs(), base.stepMs(), base.engine(), legacy);
    }

    @SuppressWarnings("unchecked")
    private static List<String> colunas(Scenario scenario) {
        return (List<String>) tabela(scenario).get("columns");
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> linhas(Scenario scenario) {
        return (List<List<Object>>) tabela(scenario).get("rows");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> tabela(Scenario scenario) {
        Map<String, Object> tabelas = (Map<String, Object>) scenario.legacy().get("tables");
        return (Map<String, Object>) tabelas.get("MISCELLANEOUS");
    }
}
