package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Depression of the H reflex by repeated stimulation — and the finding that the scenarios that turn it
 * on with the values of the original (τ 1500 ms, variation 11%) leave it <b>off for the soleus</b>.
 *
 * <p>Fifth physiological invariant of Phase 3.
 *
 * <p><b>The finding.</b> The table {@code SYNAPTIC_DYNAMICS} says, for each pair of nuclei, whether
 * the synapse is depressing ({@code D}), facilitating or neither ({@code N}). The homonymous Ia→MN
 * pathway, the one that gives the H reflex, in the public scenarios of 2026-12-22:
 *
 * <ul>
 *   <li><b>most of them</b>: no homonymous pathway with depression;</li>
 *   <li><b>those that turn it on with the values of the original</b>: LG, MG and TA with {@code D},
 *       and <b>SOL with {@code N}</b> — for the three types of motor unit, but for the S units only in
 *       {@code remoto-14} and {@code remoto-16};</li>
 *   <li><b>{@code remoto-39}</b>, with the same values: only TA with {@code D};</li>
 *   <li><b>calibrated clones</b> made for ReMoto 4, with the depression of issue #151 (τ 4500 ms,
 *       variation 1.7%): all four muscles with {@code D}, the soleus too. This test does not run
 *       them.</li>
 * </ul>
 *
 * <p>In the second item, the soleus is the <b>only</b> exception. This matters because the H reflex of
 * the soleus is the standard preparation of human neurophysiology: whoever tries to reproduce
 * post-activation depression with a scenario such as {@code remoto-17} sees none, and may conclude that
 * the model does not reproduce it.
 *
 * <p><b>The mechanism works.</b> Measured in {@code remoto-17} with a stimulus of 12 mA at 5 Hz on
 * the posterior tibial nerve, a submaximal intensity (315 of the 900 units in the first reflex):
 *
 * <table border="1">
 * <caption>Plateau of the H reflex as a fraction of the first</caption>
 * <tr><th>SOL←SOL Ia→MN</th><th>first</th><th>plateau</th><th>fraction</th></tr>
 * <tr><td>{@code N}, as published</td><td>315</td><td>315</td><td><b>1.000</b></td></tr>
 * <tr><td>{@code D}, τ 1500 ms, variation 11%</td><td>315</td><td>51</td><td><b>0.162</b></td></tr>
 * </table>
 *
 * <p>The closed form of the code predicts that the <b>conductance</b> falls to 0.564 in these
 * conditions; the <b>reflex</b> falls to 0.162 because the recruitment curve is steep — 0 units at
 * 10 mA, 315 at 12, 898 at 14 —, so taking 44% off the conductance takes away 84% of the units. The
 * amplification is expected and makes physiological sense.
 *
 * <p>This test keeps the two halves in {@code remoto-17}: that the mechanism depresses when it is on,
 * and that the published configuration does not turn it on for the soleus. If someone turns it on in
 * that scenario, {@link #semDepressaoNoSoleoOReflexoHNaoDeprime} fails — and that is exactly where a
 * conversation is wanted, not a silent test.
 */
class HReflexDepressionTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");

    /** Submáximo: 0 unidades em 10 mA, 315 em 12, 898 em 14. */
    private static final double ESTIMULO_MA = 12.0;
    private static final double PRIMEIRO_MS = 100.0;
    private static final double INTERVALO_MS = 200.0;   // 5 Hz
    private static final double DURACAO_MS = 2000.0;
    private static final int ESTIMULOS = 10;

    /** O reflexo H chega ao soma entre 10 e 12 ms; a janela cobre com folga. */
    private static final double JANELA_DE = 8.0;
    private static final double JANELA_ATE = 16.0;

    @Test
    void semDepressaoNoSoleoOReflexoHNaoDeprime() throws Exception {
        List<Integer> reflexos = reflexos(false);

        assertThat(reflexos.get(0))
                .as("o primeiro reflexo tem de ser submáximo para a medida ter o que deprimir")
                .isBetween(100, 800);

        double fracao = plato(reflexos) / (double) reflexos.get(0);
        assertThat(fracao)
                .as("As remoto-17 is published, the homonymous Ia→MN pathway of the soleus has "
                        + "DYNAMIC_TYPE = N and the H reflex does NOT depress: plateau fraction "
                        + "measured %.3f. If this assertion fails, someone turned on the depression "
                        + "of the soleus in this scenario — which may be right, but changes its H "
                        + "reflex and needs a conversation, not a test updated in silence", fracao)
                .isGreaterThan(0.95);
    }

    @Test
    void comDepressaoLigadaOReflexoHDeprimeAteUmPlato() throws Exception {
        List<Integer> reflexos = reflexos(true);

        assertThat(reflexos.get(0))
                .as("o primeiro reflexo, antes de qualquer depressão")
                .isBetween(100, 800);

        double fracao = plato(reflexos) / (double) reflexos.get(0);
        assertThat(fracao)
                .as("with the depression on (τ 1500 ms, variation 11%%) and the stimulus at 5 Hz, the "
                        + "H reflex has to fall to a stable fraction well below the first: measured "
                        + "%.3f. The mechanism exists and works; what remoto-17, as published, does "
                        + "not do is turn it on for the soleus", fracao)
                .isLessThan(0.5);
    }

    /** O tamanho do reflexo H em cada estímulo do trem. */
    private static List<Integer> reflexos(boolean deprimirSoleo) throws Exception {
        Recorder r = new Recorder();
        new LegacyEngine(1).run(cenario(deprimirSoleo), r);

        String csv = r.outputs.get("disparos-soma-SOL");
        assertThat(csv).as("a série de disparos do soma do sóleo").isNotNull();
        List<Double> instantes = csv.lines().skip(1)
                .map(linha -> Double.parseDouble(linha.split(",")[0].trim()))
                .sorted()
                .toList();

        List<Integer> reflexos = new ArrayList<>();
        for (int i = 0; i < ESTIMULOS; i++) {
            double estimulo = PRIMEIRO_MS + i * INTERVALO_MS;
            int n = 0;
            for (double t : instantes) {
                if (t >= estimulo + JANELA_DE && t <= estimulo + JANELA_ATE) {
                    n++;
                }
            }
            reflexos.add(n);
        }
        return reflexos;
    }

    /** A média dos quatro últimos: a 5 Hz o platô é alcançado por volta do sétimo estímulo. */
    private static double plato(List<Integer> reflexos) {
        return reflexos.subList(reflexos.size() - 4, reflexos.size()).stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElseThrow();
    }

    private static Scenario cenario(boolean deprimirSoleo) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(CENARIO), Scenario.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> tabelas = (Map<String, Object>) base.legacy().get("tables");

        // sem comando descendente: todo disparo do soma é evocado pelo estímulo
        List<String> neuronio = colunas(tabelas, "NEURON_TYPE");
        for (List<Object> linha : linhas(tabelas, "NEURON_TYPE")) {
            if ("CM_ext".equals(linha.get(neuronio.indexOf("CD_NEURON_TYPE")))) {
                linha.set(neuronio.indexOf("ACTIVE"), 0);
            }
        }

        List<String> nervo = colunas(tabelas, "NERVE");
        for (List<Object> linha : linhas(tabelas, "NERVE")) {
            if ("PTN".equals(linha.get(nervo.indexOf("CD_NERVE")))) {
                linha.set(nervo.indexOf("ACTIVE"), 1);
                linha.set(nervo.indexOf("START"), PRIMEIRO_MS);
                linha.set(nervo.indexOf("STOP"), DURACAO_MS);
                linha.set(nervo.indexOf("PEAK"), ESTIMULO_MA);
                linha.set(nervo.indexOf("FREQUENCY"), 1000.0 / INTERVALO_MS);
            }
        }

        if (deprimirSoleo) {
            List<String> dinamica = colunas(tabelas, "SYNAPTIC_DYNAMICS");
            int ligadas = 0;
            for (List<Object> linha : linhas(tabelas, "SYNAPTIC_DYNAMICS")) {
                boolean homonimaDoSoleo = "SOL".equals(linha.get(dinamica.indexOf("CD_NUCLEUS")))
                        && "SOL".equals(linha.get(dinamica.indexOf("CD_NUCLEUS_PRE")))
                        && String.valueOf(linha.get(dinamica.indexOf("CD_CONDUCTANCE_TYPE")))
                                .contains("Ia-MN");
                if (homonimaDoSoleo) {
                    linha.set(dinamica.indexOf("DYNAMIC_TYPE"), "D");
                    linha.set(dinamica.indexOf("TAU"), 1500);
                    linha.set(dinamica.indexOf("VARIATION"), 11);
                    ligadas++;
                }
            }
            assertThat(ligadas)
                    .as("linhas Ia→MN homônimas do sóleo na tabela de dinâmica sináptica")
                    .isEqualTo(3);
        }

        return base.withDuration(DURACAO_MS);
    }

    @SuppressWarnings("unchecked")
    private static List<String> colunas(Map<String, Object> tabelas, String tabela) {
        return (List<String>) ((Map<String, Object>) tabelas.get(tabela)).get("columns");
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> linhas(Map<String, Object> tabelas, String tabela) {
        return (List<List<Object>>) ((Map<String, Object>) tabelas.get(tabela)).get("rows");
    }
}
