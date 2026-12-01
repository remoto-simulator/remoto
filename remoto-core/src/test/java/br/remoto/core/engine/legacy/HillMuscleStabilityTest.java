package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O músculo de Hill acima do limiar de estabilidade do Euler explícito (motor {@code hill1}).
 *
 * <p>Com o passo padrão de 0,05 ms, o Euler explícito da massa do músculo fica instável quando a
 * inclinação da força-velocidade, que age como amortecedor, faz λ·dt passar de 2: no sóleo, a
 * partir de ~43% de ativação. O músculo passava a oscilar com período de dois passos — a força
 * exportada alternando 1293 e 1907 N, a aceleração +507 e −364 m/s² — e o fuso respondia à
 * aceleração com rajadas de Ia de 450 Hz. Com o mesmo comando e passo de 0,025 ms, a aceleração
 * era de 0,002 m/s²: a oscilação era numérica.
 *
 * <p>Este teste leva o {@code aidp-force-task-s0} ao comando da CVM e cobra, na janela em que a
 * ativação já passou do limiar, que o músculo não oscile. Antes da correção, a aceleração ali
 * chegava a 1040 m/s², e a força alternava 53% de uma amostra para a seguinte.
 */
class HillMuscleStabilityTest {

    private static final double JUMP_MS = 100;
    private static final double DURATION_MS = 800;
    private static final double FROM_MS = 600;

    private static Recorder run;

    @BeforeAll
    static void runTheMaximalCommand() throws Exception {
        run = new Recorder();
        new LegacyEngine(4).run(scenario(), run);
    }

    @Test
    void aAtivacaoPassaDoLimiarDeEstabilidadeDoEulerExplicito() {
        double activation = mean(window("musculo-ativacao-s-SOL"));
        assertThat(activation)
                .as("sem passar do limiar (~0,43 no sóleo) o teste não prova nada: ativação S %.3f",
                        activation)
                .isGreaterThan(0.6);
    }

    @Test
    void oMusculoNaoOscilaDePassoEmPasso() {
        double[] a = window("musculo-aceleracao-SOL");
        double max = 0;
        for (double x : a) {
            max = Math.max(max, Math.abs(x));
        }
        assertThat(max)
                .as("aceleração do sóleo acima do limiar: %.3f m/s² (com Euler explícito, 1040 m/s²)", max)
                .isLessThan(10);
    }

    @Test
    void aForcaExportadaNaoAlterna() {
        double[] f = window("forca-SOL");
        double alternation = 0;
        for (int i = 0; i + 1 < f.length; i++) {
            alternation += Math.abs(f[i + 1] - f[i]);
        }
        alternation /= (f.length - 1);
        double relative = alternation / mean(f);
        assertThat(relative)
                .as("variação média da força do sóleo de uma amostra para a seguinte: %.4f%% da "
                        + "média (com Euler explícito, 53%%)", 100 * relative)
                .isLessThan(0.005);
    }

    // ------------------------------------------------------------------ support

    private static double[] window(String name) {
        String csv = run.outputs.get(name);
        assertThat(csv).as("a série %s", name).isNotNull();
        List<Double> values = new ArrayList<>();
        csv.lines().skip(1).forEach(line -> {
            String[] p = line.split(",");
            if (Double.parseDouble(p[0]) >= FROM_MS) {
                values.add(Double.parseDouble(p[1]));
            }
        });
        assertThat(values).as("amostras de %s depois de %.0f ms", name, FROM_MS).isNotEmpty();
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static double mean(double[] x) {
        double s = 0;
        for (double v : x) {
            s += v;
        }
        return s / x.length;
    }

    /** {@code aidp-force-task-s0} com o comando da CVM (250 Hz) desde {@value #JUMP_MS} ms. */
    @SuppressWarnings("unchecked")
    private static Scenario scenario() throws Exception {
        Scenario s = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "aidp-force-task-s0.json")), Scenario.class);
        Map<String, Object> settings = (Map<String, Object>) s.legacy().get("settings");
        settings.put("tractSeries", Map.of("DT:CM_ext", List.of(
                List.of(0.0, 40.0), List.of(JUMP_MS, 40.0), List.of(JUMP_MS, 250.0), List.of(DURATION_MS, 250.0))));
        return s.withDuration(DURATION_MS);
    }
}
