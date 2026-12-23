package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nenhum intervalo entre disparos pode ser menor que o período refratário absoluto, e o teto de
 * taxa é exatamente {@code 1 / refratário}.
 *
 * <p>Segundo invariante fisiológico da suíte.
 *
 * <p><b>Por que o cenário é forçado.</b> Nos cenários publicados o refratário <b>nunca vigora</b>:
 * em {@code legacy-current-ramp-mg}, com a rampa original de 0 a 20 nA, o menor intervalo medido é de
 * <b>23,26 ms</b> contra um refratário de 5 ms — quem limita a taxa é a pós-hiperpolarização, não
 * o refratário. Um teste sobre os cenários como estão passaria por vacuidade, sem nunca tocar o
 * mecanismo que diz guardar. Por isso este leva a rampa a 300 nA, muito acima da maior reobase do
 * pool (41 nA), e aí as unidades saturam no teto.
 *
 * <p><b>O que foi medido</b> na variante de 2000 ms: 600 unidades, 217.546 intervalos, mínimo de
 * <b>5,000000000 ms</b> e <b>93,3%</b> dos intervalos exatamente no teto.
 *
 * <p><b>A tolerância não é folga, é representação.</b> 266 intervalos aparecem abaixo de 5 ms, e
 * todos por menos de 1,2 × 10⁻¹³ ms — cerca de um ulp dos instantes envolvidos, que estão na casa
 * de 1000 ms. O motor garante {@code instante >= último + refratário} por construção
 * ({@code Membrane.spikeInstant} devolve {@code max(cruzamento, último + refratário)}), mas a
 * <b>subtração</b> de dois instantes grandes perde bits. Comparar a diferença com o refratário sem
 * tolerância testaria a aritmética de ponto flutuante, não o modelo.
 *
 * <p>O teto ser atingido <b>exatamente</b> depende da interpolação do instante do disparo
 * (commit {@code c9bf6a8}): antes dela o portão refratário só abria num múltiplo do passo, e com
 * 5 ÷ 0,05 = 100 o primeiro ponto elegível era o 101º — o teto era 5,05 ms, nunca 5,00.
 */
class RefractoryCeilingTest {

    private static final Path CENARIO = Path.of("..", "scenarios", "legacy-current-ramp-mg.json");

    /** Bem acima da maior reobase do pool (41 nA), para levar as unidades ao teto. */
    private static final double CORRENTE_NA = 300;
    /** A rampa sobe neste tempo; o resto da simulação fica no platô. */
    private static final double SUBIDA_MS = 1000;
    private static final double DURACAO_MS = 1500;

    /** Um ulp dos instantes envolvidos é ~2,3 × 10⁻¹³ ms; isto é quatro ordens acima disso. */
    private static final double TOLERANCIA_MS = 1e-9;

    @Test
    void nenhumIntervaloFicaAbaixoDoRefratarioEOTetoEAtingido() throws Exception {
        Scenario cenario = saturado();
        double refratario = refratario(cenario);
        assertThat(refratario).as("o refratário do soma do motoneurônio tem de vir do cenário")
                .isGreaterThan(0);

        Recorder r = new Recorder();
        new LegacyEngine(1).run(cenario, r);

        List<Double> intervalos = intervalos(r, "disparos-soma-MG");
        assertThat(intervalos.size())
                .as("intervalos suficientes para a medida valer algo")
                .isGreaterThan(10_000);

        double menor = intervalos.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
        assertThat(menor)
                .as("o menor intervalo entre disparos não pode ficar abaixo do refratário de %s ms. "
                        + "A tolerância de %s ms cobre a perda de bits na subtração de dois "
                        + "instantes grandes, não folga no modelo", refratario, TOLERANCIA_MS)
                .isGreaterThan(refratario - TOLERANCIA_MS);

        long noTeto = intervalos.stream()
                .filter(d -> StrictMath.abs(d - refratario) < TOLERANCIA_MS)
                .count();
        assertThat(100.0 * noTeto / intervalos.size())
                .as("a maior parte dos intervalos tem de estar NO teto: sem isso o teste passa por "
                        + "vacuidade, sem nunca exercitar o mecanismo que diz guardar. Se cair, "
                        + "confira se a corrente injetada ainda satura o pool")
                .isGreaterThan(50);
    }

    /** O cenário da rampa, com a corrente elevada até o pool saturar no refratário. */
    private Scenario saturado() throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(CENARIO), Scenario.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> tabelas = (Map<String, Object>) base.legacy().get("tables");
        @SuppressWarnings("unchecked")
        Map<String, Object> corrente = (Map<String, Object>) tabelas.get("INJECTED_CURRENT");
        @SuppressWarnings("unchecked")
        List<String> colunas = (List<String>) corrente.get("columns");
        @SuppressWarnings("unchecked")
        List<List<Object>> linhas = (List<List<Object>>) corrente.get("rows");

        int iAtivo = colunas.indexOf("ACTIVE");
        int iAmp = colunas.indexOf("AMP");
        int iLargura = colunas.indexOf("WIDTH");
        assertThat(iAtivo).isNotNegative();
        assertThat(iAmp).isNotNegative();
        assertThat(iLargura).isNotNegative();

        int alteradas = 0;
        for (List<Object> linha : linhas) {
            if (((Number) linha.get(iAtivo)).intValue() == 1) {
                linha.set(iAmp, CORRENTE_NA);
                linha.set(iLargura, SUBIDA_MS);
                alteradas++;
            }
        }
        assertThat(alteradas).as("linhas de corrente injetada ativas no cenário").isPositive();

        return base.withDuration(DURACAO_MS);
    }

    /** {@code mnSomaRefractoryPeriod} da tabela MISCELLANEOUS do cenário. */
    private static double refratario(Scenario cenario) {
        @SuppressWarnings("unchecked")
        Map<String, Object> tabelas = (Map<String, Object>) cenario.legacy().get("tables");
        @SuppressWarnings("unchecked")
        Map<String, Object> misc = (Map<String, Object>) tabelas.get("MISCELLANEOUS");
        @SuppressWarnings("unchecked")
        List<String> colunas = (List<String>) misc.get("columns");
        @SuppressWarnings("unchecked")
        List<List<Object>> linhas = (List<List<Object>>) misc.get("rows");

        int iPropriedade = colunas.indexOf("PROPERTY");
        int iValor = colunas.indexOf("VALUE");
        for (List<Object> linha : linhas) {
            if ("mnSomaRefractoryPeriod".equals(linha.get(iPropriedade))) {
                return ((Number) linha.get(iValor)).doubleValue();
            }
        }
        return Double.NaN;
    }

    /** Todos os intervalos entre disparos consecutivos da mesma unidade. */
    private static List<Double> intervalos(Recorder r, String serie) {
        String csv = r.outputs.get(serie);
        assertThat(csv).as("a série %s tem de estar no resultado", serie).isNotNull();

        Map<Integer, List<Double>> porUnidade = new TreeMap<>();
        csv.lines().skip(1).forEach(linha -> {
            String[] campos = linha.split(",");
            porUnidade.computeIfAbsent(Integer.parseInt(campos[1].trim()), k -> new ArrayList<>())
                    .add(Double.parseDouble(campos[0].trim()));
        });

        List<Double> intervalos = new ArrayList<>();
        porUnidade.values().forEach(instantes -> {
            instantes.sort(null);
            for (int i = 1; i < instantes.size(); i++) {
                intervalos.add(instantes.get(i) - instantes.get(i - 1));
            }
        });
        return intervalos;
    }
}
