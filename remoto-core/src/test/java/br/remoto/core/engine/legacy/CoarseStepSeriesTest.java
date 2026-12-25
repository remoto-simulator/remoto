package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every series of a run with a step above 0.05 ms has a sample per step.
 *
 * <p>The engine thins the series of the muscles, the tendons, the receptors and the joint to about
 * 20 kHz ({@code Sample}). At a step above 0.05 ms there is nothing to thin, but up to the engine
 * {@code cmp1} the ratio of the frequencies was truncated to 0 there, and each of those series came
 * out with its first sample only: in 10 ms at 0.1 ms, 62 of the 108 series of
 * {@code legacy-force-task}, the force and the torque among them, had 1 sample and the others 100.
 * The run ended with success and said nothing.
 *
 * <p>The scenarios are one for each model of the joint, isometric, position task and inverted
 * pendulum, all with the Hill muscle, and the default scenario of the soleus, whose muscle also
 * stores the force of single motor units, several series in one list.
 */
class CoarseStepSeriesTest {

    private static final double STEP_MS = 0.1;
    private static final int STEPS = 50;

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Test
    void isometricAnkle() throws Exception {
        assertASamplePerStep("legacy-force-task", "forca-SOL", "torque", "articulacao-angulo", "fuso-ia-SOL");
    }

    @Test
    void positionTask() throws Exception {
        assertASamplePerStep("legacy-position-task", "forca-SOL", "torque", "articulacao-velocidade");
    }

    @Test
    void invertedPendulum() throws Exception {
        assertASamplePerStep("legacy-postural-control", "forca-SOL", "torque", "articulacao-centro-pressao");
    }

    @Test
    void forceOfSingleMotorUnits() throws Exception {
        assertASamplePerStep("legacy-soleus-contraction", "forca-SOL", "torque");
    }

    private void assertASamplePerStep(String id, String... expected) throws Exception {
        Scenario scenario = mapper.readValue(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class)
                .withDuration(STEPS * STEP_MS).withStep(STEP_MS);
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);

        List<Double> steps = new ArrayList<>();
        for (int i = 0; i < STEPS; i++) {
            steps.add(i * STEP_MS);
        }
        Map<String, Integer> samples = new TreeMap<>();
        Map<String, Integer> wrong = new TreeMap<>();
        r.outputs.forEach((name, csv) -> {
            if (csv.startsWith("t_ms,valor[")) {
                List<Double> times = times(csv);
                samples.put(name, times.size());
                if (!times.equals(steps)) {
                    wrong.put(name, times.size());
                }
            }
        });
        assertThat(samples).as("the series of %s this test is about", id).containsKeys(expected);
        assertThat(wrong)
                .as("series of %s, with their number of samples, that do not have one at each of the %d steps of "
                        + "%s ms: the decimation to 20 kHz drops samples at a step that needs none", id, STEPS, STEP_MS)
                .isEmpty();
    }

    private static List<Double> times(String csv) {
        List<Double> times = new ArrayList<>();
        String[] lines = csv.split("\n");
        for (int i = 1; i < lines.length; i++) {
            times.add(Double.parseDouble(lines[i].substring(0, lines[i].indexOf(','))));
        }
        return times;
    }
}
