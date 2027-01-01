package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The notice of a tract whose axons fire above what a descending neuron sustains (issue #230): the rate is that of the command,
 * by the rules of the generator of the tract, and a burst shorter than the window does not count.
 */
class TractRateNoticeTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @ParameterizedTest
    @CsvSource({
            // mean (ms), signal, target, start, stop, peak, width: the rate expected
            "12, none,      ISI,  0,    0,    0,   0,   83.3333",
            "0,  constant,  rate, 0,    2000, 300, 0,   300",
            "0,  constant,  rate, 0,    2000, 100, 0,   100",
            "20, constant,  rate, 0,    2000, 75,  0,   125",
            "20, constant,  ISI,  0,    2000, -12, 0,   125",
            // 300 spikes/s for 20 ms are 60 on the mean of the window
            "0,  constant,  rate, 1000, 1020, 300, 0,   60",
            "0,  trapezoid, rate, 0,    1500, 200, 500, 200",
            // a negative rate is silence, and not the shortest interval
            "20, constant,  rate, 0,    2000, -80, 0,   0",
            // without a mean interval the tract is silent outside the window of its signal
            "0,  none,      ISI,  0,    0,    0,   0,   0",
            // the drawn signals count by their mean
            "0,  random,    rate, 0,    2000, 300, 0,   150",
            "0,  stochastic, rate, 0,   2000, 30,  4,   120"})
    void theRateIsThatOfTheCommand(double mean, String signal, String target, double start, double stop, double peak, double width,
                                   double expected) {
        assertThat(TractRateNotice.highestRate(tract(mean, signal, target, start, stop, peak, width), 2000))
                .isCloseTo(expected, within(0.5));
    }

    @Test
    void theSeriesAndTheConditions() {
        NeuronVO tract = tract(0, "series", "rate", 0, 0, 0, 0);
        tract.setRateSeriesPoints(new double[] {0, 0, 1000, 150, 2000, 150});
        assertThat(TractRateNotice.of(tract, 2000).rate()).isEqualTo(150);
        // a run that ends before the command goes above the limit
        assertThat(TractRateNotice.of(tract, 600)).isNull();
        tract.setActive(false);
        assertThat(TractRateNotice.of(tract, 2000)).as("off").isNull();
        tract.setActive(true);
        tract.setType("excitatory_MN");
        assertThat(TractRateNotice.of(tract, 2000)).as("not a descending tract").isNull();
        assertThat(TractRateNotice.of(tract(0, "constant", "rate", 0, 2000, 100, 0), 2000)).as("at the limit").isNull();
    }

    /** The legacy scenarios stay as they are: the notice says it, and nothing refuses them. */
    @Test
    void aLegacyForceTaskShowsItAndTheHeldPositionDoesNot() throws IOException {
        assertThat(notices("legacy-force-task")).singleElement().satisfies(n -> assertThat(n.rate()).isEqualTo(250));
        assertThat(notices("h-reflex-m-wave")).isEmpty();
        assertThat(notices("ankle-perturbations")).as("69 spikes/s").isEmpty();
        assertThat(notices("maximal-contraction-triceps")).as("at the limit").isEmpty();
    }

    /** A calibrated scenario asks no axon for more than it sustains (issue #194): the one left is still to be made again. */
    @Test
    void noCalibratedScenarioIsAboveTheLimit() throws IOException {
        List<String> above = new java.util.ArrayList<>();
        try (var files = java.nio.file.Files.list(SCENARIOS)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String id = file.getFileName().toString().replace(".json", "");
                if (!id.startsWith("legacy-") && !notices(id).isEmpty()) {
                    above.add(id);
                }
            }
        }
        assertThat(above).containsExactly("delta-f-ta-ageing");
    }

    /** The limit of the axons of a tract is above that of the cells of a type, and the ankle profile fits in it. */
    @Test
    void theScreenKeepsTheAxonsOfTheAnkleProfileAndSaysWhatTheyStandFor() throws IOException {
        LegacyEditor editor = open("maximal-contraction-ta");
        ScreenView view = editor.view("input", Map.of());
        assertThat(view.notes()).anySatisfy(n -> assertThat(n).contains("cortex, brain stem and interneurons").contains("not an anatomical count"));
        String field = view.sections().get(0).rows().stream().filter(r -> r.label().contains("CM_flex")).flatMap(r -> r.cells().stream())
                .map(ScreenView.Cell::name).filter(n -> n != null && n.endsWith("quantity")).findFirst().orElseThrow();
        // the box that says that the tract is on goes with the number, as in the form of the page
        String active = view.sections().get(0).rows().stream().filter(r -> r.label().contains("CM_flex")).flatMap(r -> r.cells().stream())
                .filter(c -> c.kind() == Field.Kind.BOOLEAN && c.checked()).map(ScreenView.Cell::name).findFirst().orElseThrow();
        assertThat(editor.apply("input", Map.of(), Map.of(active, "true", field, "1800"))).isEmpty();
        assertThat(axons(editor, "CM_flex")).isEqualTo(1800);
        assertThat(editor.apply("input", Map.of(), Map.of(active, "true", field, "9000"))).isEmpty();
        assertThat(axons(editor, "CM_flex")).isEqualTo(ReMoto.maxAxonsPerTract);
    }

    private static int axons(LegacyEditor editor, String type) {
        return editor.tracts().stream().filter(t -> t.key().equals("DT:" + type)).findFirst().orElseThrow().axons();
    }

    private static List<TractRateNotice> notices(String scenario) throws IOException {
        return open(scenario).tractRateNotices();
    }

    private static LegacyEditor open(String scenario) throws IOException {
        Scenario s = new JsonCodec().read(SCENARIOS.resolve(scenario + ".json"), Scenario.class);
        return LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
    }

    private static NeuronVO tract(double mean, String signal, String target, double start, double stop, double peak, double width) {
        NeuronVO tract = new NeuronVO();
        tract.setCdNucleus("DT");
        tract.setType("CM_ext");
        tract.setActive(true);
        tract.setQuantity(400);
        tract.setMean(mean);
        tract.setCdSignal(signal);
        tract.setModType(target);
        tract.setIni(start);
        tract.setFin(stop);
        tract.setAmp(peak);
        tract.setWidth(width);
        return tract;
    }
}
