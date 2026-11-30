package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.Nerve;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The frequency of a nerve stimulation is modulated by the modulating columns of the configuration
 * (TINI, TFIN, AMP, FREQ), not by the window, amplitude and frequency of the stimulus itself.
 *
 * <p>The original built the modulating signal from the stimulus fields, ten lines below where it
 * read the modulating ones. {@code NerveStimulation.step} uses {@code period = 1000 / (freq +
 * signal.value(t))}, so {@code projectfr-antidromic-stimulation}, which declares 60 Hz and 20 mA
 * with a constant modulation of +60 Hz from 200 to 300 ms, stimulated at 80 Hz from 100 to 300 ms:
 * 60 Hz plus the 20 mA of the stimulus. Found by the test campaign on 2026-11-30 (17 pulses 12.50 ms
 * apart). Engine suffix {@code nrv1}.
 */
class NerveModulationTest {

    private static final double STEP = 0.05;

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private NerveVO antidromicNerve() throws IOException {
        Scenario s = mapper.readValue(
                Files.readAllBytes(Path.of("..", "scenarios", "projectfr-antidromic-stimulation.json")), Scenario.class);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(s.legacy()));
        for (Object o : conf.getAllNerves()) {
            NerveVO n = (NerveVO) o;
            if ("PTN".equals(n.getCdNerve())) {
                return n;
            }
        }
        throw new AssertionError("the scenario has no PTN nerve");
    }

    @Test
    void theModulatingSignalTakesTheModulatingColumns() throws IOException {
        NerveVO nerve = antidromicNerve();

        assertThat(nerve.getSignal().getTini()).isEqualTo(nerve.getModulating_tini()).isEqualTo(200);
        assertThat(nerve.getSignal().getTfin()).isEqualTo(nerve.getModulating_tfin()).isEqualTo(300);
        assertThat(nerve.getSignal().getAmp()).isEqualTo(nerve.getModulating_amp()).isEqualTo(60);
        assertThat(nerve.getSignal().getFreq()).isEqualTo(nerve.getModulating_freq());
        // the stimulus keeps its own window, amplitude and frequency
        assertThat(nerve.getTini()).isEqualTo(100);
        assertThat(nerve.getTfin()).isEqualTo(300);
        assertThat(nerve.getAmp()).isEqualTo(20);
        assertThat(nerve.getFreq()).isEqualTo(60);
    }

    @Test
    void theTrainRunsAtItsFrequencyAndAtTheModulatedOneInsideTheModulation() throws IOException {
        Nerve nerve = new Nerve(antidromicNerve(), STEP);

        List<Double> starts = new ArrayList<>();
        boolean on = false;
        for (int i = 0; i * STEP <= 320; i++) {
            double t = i * STEP;
            nerve.atualize(t);
            boolean now = nerve.getIntensity() > 0;
            if (now && !on) {
                starts.add(t);
            }
            on = now;
        }

        List<Double> before = new ArrayList<>();
        List<Double> during = new ArrayList<>();
        for (int k = 1; k < starts.size(); k++) {
            double interval = starts.get(k) - starts.get(k - 1);
            (starts.get(k) <= 200 ? before : during).add(interval);
        }
        assertThat(starts.get(0)).isCloseTo(100, within(STEP));
        assertThat(before).as("60 Hz from 100 to 200 ms, not 80").isNotEmpty()
                .allSatisfy(d -> assertThat(d).isCloseTo(1000.0 / 60, within(STEP + 1e-9)));
        assertThat(during.subList(1, during.size())).as("60 + 60 Hz from 200 to 300 ms").isNotEmpty()
                .allSatisfy(d -> assertThat(d).isCloseTo(1000.0 / 120, within(STEP + 1e-9)));
        assertThat(starts.get(starts.size() - 1)).as("nothing after the window").isLessThanOrEqualTo(300);
    }
}
