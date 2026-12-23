package br.remoto.core.engine.legacy;

import br.remoto.core.model.ModelStoppedException;
import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * A run that reaches a state with no finite value stops with an error and writes no result (issue
 * #198): up to 4.10.0 it went on to the end and wrote NaN as if it were a result.
 */
class ModelStoppedTest {

    private static final String HILL = "legacy-ankle-perturbations";

    /**
     * With 80 degrees at the optimal length the soleus has no angle at the length it starts from,
     * 0.97026: the first step stops the run. The way there is in {@code HillPennationLimitTest}.
     */
    @Test
    void theRunStopsWithTheMuscleTheInstantAndTheLengthAndWritesNothing() throws Exception {
        Scenario scenario = edited("HILL_TYPE_MUSCULOTENDON_PARAMETERS", "CD_MUSCLE", "SOL", "PENNATION_ANGLE", 80);
        Recorder recorder = new Recorder();

        ModelStoppedException stop = catchThrowableOfType(ModelStoppedException.class,
                () -> new LegacyEngine(1).run(scenario, recorder));

        assertThat(stop).isNotNull().hasMessage("model: the Hill muscle SOL has no pennation angle at 0 ms: its fibers "
                + "are at 0.97026 of the optimal length, and under 0.984808 there is none");
        assertThat(recorder.outputs).as("no result of a run that stopped").isEmpty();
        assertThat(recorder.lastProgress).isLessThan(1);
    }

    /**
     * A nucleus with afferents and no motoneuron has a Hill muscle with no unit. Its state and the
     * torque of the ankle were NaN from the first step; now the muscle is passive.
     */
    @Test
    void aMuscleWithNoMotoneuronIsPassive() throws Exception {
        Scenario scenario = edited("NEURON_TYPE", "CD_NUCLEUS", "MG", "ACTIVE", 0);
        Recorder recorder = new Recorder();
        new LegacyEngine(1).run(scenario, recorder);

        assertThat(recorder.outputs).containsKeys("torque", "forca-SOL", "forca-MG");
        recorder.outputs.forEach((name, text) -> assertThat(text).as(name).doesNotContain("NaN").doesNotContain("Infinity"));
    }

    /** 5 ms of the scenario, with a value in the rows of a table that have {@code value} in {@code key}. */
    private static Scenario edited(String table, String key, String value, String column, Object cell) throws Exception {
        Scenario base = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", HILL + ".json")), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(base.legacy());
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        LegacyConfig.Table old = tables.get(table);
        int where = old.columns().indexOf(key);
        int category = old.columns().indexOf("CD_CATEGORY");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : old.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if (value.equals(row.get(where)) && (category < 0 || "MN".equals(row.get(category)))) {
                copy.set(old.columns().indexOf(column), cell);
            }
            rows.add(copy);
        }
        tables.put(table, new LegacyConfig.Table(old.columns(), rows));
        LegacyConfig edited = new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
        return new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), 5.0, base.stepMs(),
                Scenario.ENGINE_LEGACY, LegacyJson.toMap(edited));
    }
}
