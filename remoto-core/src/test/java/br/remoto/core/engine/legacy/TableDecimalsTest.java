package br.remoto.core.engine.legacy;

import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.stimulus.NerveStimulation;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.NerveVO;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A long period written as a frequency reaches the nerve as it was written (issue #264): 1/15 Hz is one pulse every 15 s, and
 * with the 4 decimals of the tables of the original program it was 0.0667 Hz, one every 14 992.5 ms, without notice. It pins
 * the two places that rounded, the reading of a scenario and the saving by the editor, because one of them alone would bring
 * the error back.
 */
class TableDecimalsTest {

    private static final double STEP_MS = 0.05;

    @Test
    void aPulseEveryFifteenSecondsComesEveryFifteenSeconds() throws IOException {
        LegacyConfig written = withFrequency(1 / 15.0);
        assertThat(secondPulse(written)).as("the second pulse of the scenario as it was written (ms)").isEqualTo(15000, within());

        LegacyConfig saved = LegacyConfigurations.store(LegacyConfigurations.load(written), written);
        assertThat(secondPulse(saved)).as("the second pulse after the editor saves the scenario (ms)").isEqualTo(15000, within());
    }

    private static org.assertj.core.data.Offset<Double> within() {
        return org.assertj.core.data.Offset.offset(STEP_MS + 1e-9);
    }

    /** When the second pulse of the train of the tibial nerve starts, from the frequency that the engine has. */
    private static double secondPulse(LegacyConfig config) {
        NerveVO nerve = LegacyConfigurations.load(config).getNerve("PTN");
        NerveStimulation train = new NerveStimulation(0, 20000, 1, nerve.getFreq(),
                new Modulation(Modulation.Shape.NONE, 0, 0, 0, 0, 0, 0, 0, 0), false, 0, 0, 0, STEP_MS);
        for (int i = 0; i * STEP_MS < 20000; i++) {
            train.step(i * STEP_MS);
            if (i * STEP_MS > 100 && train.intensity() > 0) {
                return i * STEP_MS;
            }
        }
        throw new AssertionError("no second pulse in 20 s");
    }

    private static LegacyConfig withFrequency(double hz) throws IOException {
        LegacyConfig config = LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "legacy-h-reflex-conditioned.json")), Scenario.class).legacy());
        LegacyConfig.Table nerves = config.tables().get("NERVE");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : nerves.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if ("PTN".equals(row.get(nerves.columns().indexOf("CD_NERVE")))) {
                copy.set(nerves.columns().indexOf("FREQUENCY"), hz);
            }
            rows.add(copy);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("NERVE", new LegacyConfig.Table(nerves.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }
}
