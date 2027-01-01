package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.tract.TractSpikeGenerator;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.NeuronVO;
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
import static org.assertj.core.api.Assertions.within;

/**
 * The cards of the screen Descending Commands (issue #246): the form of the page is the one of the lists, and the generator
 * of the engine is the judge of which fields a command uses and of the rate that a card gives.
 */
class TractCardsTest {

    private static final int DURATION_MS = 3000;
    private static final double STEP_MS = 0.05;
    private static final List<String> SIGNALS = List.of("none", "constant", "ramp", "random", "sine", "square", "trapezoid", "triangle",
            "AM", "series");

    static Stream<Path> scenarios() throws IOException {
        return Files.list(Path.of("..", "scenarios")).filter(p -> p.toString().endsWith(".json")).sorted();
    }

    /** With {@code EditorSaveTruthTest}, which posts the lists untouched, it says that a save of the cards changes nothing. */
    @ParameterizedTest
    @MethodSource("scenarios")
    void theCardsHaveEveryFieldOfTheListsOnce(Path file) {
        Scenario s = new JsonCodec().read(file, Scenario.class);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
        ScreenView view = editor.view("input", Map.of());
        TractCards cards = TractCards.of(view, editor.tracts(), editor.tractCommands(), editor.wholeCommand());
        List<String> lists = new ArrayList<>();
        for (int p = 0; p < view.sections().size(); p++) {
            if (p != TractCards.NOISE) {
                view.sections().get(p).rows().forEach(r -> r.cells().forEach(c -> lists.add(c.name() + "=" + c.value() + "=" + c.selected())));
            }
        }
        assertThat(cards.cells().stream().map(c -> c.name() + "=" + c.value() + "=" + c.selected()).toList())
                .containsExactlyInAnyOrderElementsOf(lists);
        assertThat(cards.on()).allSatisfy(c -> assertThat(c.active().checked()).isTrue());
        assertThat(cards.off()).allSatisfy(c -> assertThat(c.active().checked()).isFalse());
    }

    /** One value of each field that every signal feels, and another. */
    private record Command(String signal, String target, double mean, double ini, double fin, double amp, double freq, double delay,
                           double width, double modFreq, double modFactor, double[] series) {

        static Command of(String signal, String target, double mean) {
            return new Command(signal, target, mean, 400, 2400, 12, 1.3, 90, 500, 0.7, 0.5, new double[] {200, 5, 1500, 30, 2600, 10});
        }

        Command changed(String property) {
            return switch (property) {
                case "modType" -> new Command(signal, target.equals("rate") ? "ISI" : "rate", mean, ini, fin, amp, freq, delay, width, modFreq, modFactor, series);
                case "ini" -> new Command(signal, target, mean, 700, fin, amp, freq, delay, width, modFreq, modFactor, series);
                case "fin" -> new Command(signal, target, mean, ini, 1300, amp, freq, delay, width, modFreq, modFactor, series);
                case "amp" -> new Command(signal, target, mean, ini, fin, 19, freq, delay, width, modFreq, modFactor, series);
                case "freq" -> new Command(signal, target, mean, ini, fin, amp, 2.1, delay, width, modFreq, modFactor, series);
                case "delay" -> new Command(signal, target, mean, ini, fin, amp, freq, 210, width, modFreq, modFactor, series);
                case "width" -> new Command(signal, target, mean, ini, fin, amp, freq, delay, 330, modFreq, modFactor, series);
                case "modFreq" -> new Command(signal, target, mean, ini, fin, amp, freq, delay, width, 1.9, modFactor, series);
                case "modFactor" -> new Command(signal, target, mean, ini, fin, amp, freq, delay, width, modFreq, 0.9, series);
                case "rateSeries" -> new Command(signal, target, mean, ini, fin, amp, freq, delay, width, modFreq, modFactor,
                        new double[] {200, 5, 1500, 40, 2600, 10});
                default -> throw new IllegalArgumentException(property);
            };
        }

        Modulation modulation() {
            return signal.equals("series") ? Modulation.series(series)
                    : new Modulation(Modulation.Shape.of(signal), ini, fin, amp, freq, width, delay, modFreq, modFactor);
        }

        /** The mean rate of an axon at each ms, in spikes/s, as the generator of the engine has it; 0 where it cannot fire. */
        double[] rates() {
            br.remoto.core.model.random.Rng.seed(17);
            Modulation m = modulation();
            TractSpikeGenerator g = new TractSpikeGenerator(TractSpikeGenerator.Distribution.POISSON, mean, 1, m, target.equals("rate"),
                    STEP_MS, new TractSpikeGenerator.Output() {
                        @Override
                        public void fire(double t) {
                        }

                        @Override
                        public void record(double t) {
                        }

                        @Override
                        public void unrecordFirst() {
                        }
                    });
            double[] rates = new double[DURATION_MS];
            for (int i = 0; i < rates.length; i++) {
                double t = i + 0.5;
                double interval = g.meanValue(t);
                boolean fires = mean > Modulation.T_TOLERANCE || t > m.tini() && t < m.tfin() + Modulation.T_TOLERANCE;
                rates[i] = fires ? Math.round(1e6 * 1000 / interval) / 1e6 : 0;
            }
            return rates;
        }

        NeuronVO tract() {
            NeuronVO n = new NeuronVO();
            n.setCdNucleus("DT");
            n.setType("CM_ext");
            n.setActive(true);
            n.setQuantity(400);
            n.setMean(mean);
            n.setCdSignal(signal);
            n.setModType(target);
            n.setIni(ini);
            n.setFin(fin);
            n.setAmp(amp);
            n.setFreq(freq);
            n.setDelay(delay);
            n.setWidth(width);
            n.setModFreq(modFreq);
            n.setModFactor(modFactor);
            n.setRateSeriesPoints(series);
            return n;
        }
    }

    static Stream<Command> commands() {
        return SIGNALS.stream().flatMap(s -> Stream.of("ISI", "rate").flatMap(t -> Stream.of(0.0, 40.0).map(m -> Command.of(s, t, m))));
    }

    /** A failure names a field that the card hides and the engine reads, or that it shows for nothing. */
    @ParameterizedTest
    @MethodSource("commands")
    void aFieldIsInSightWhenTheGeneratorReadsIt(Command command) {
        for (String property : List.of("modType", "ini", "fin", "amp", "freq", "delay", "width", "modFreq", "modFactor", "rateSeries")) {
            boolean read = !java.util.Arrays.equals(command.rates(), command.changed(property).rates());
            assertThat(TractCards.rule(property).shows(command.signal(), command.mean(), "P"))
                    .as("%s with %s, target %s and a mean ISI of %s", property, command.signal(), command.target(), command.mean()).isEqualTo(read);
        }
    }

    /** The rate of a card is the largest mean over 100 ms of the rate the generator works with. A drawn signal counts by its mean. */
    @ParameterizedTest
    @MethodSource("commands")
    void theRateIsTheOneOfTheGenerator(Command command) {
        double shown = TractRateNotice.highestRate(command.tract(), DURATION_MS);
        double[] rates = command.signal().equals("random") ? new Command("constant", command.target(), command.mean(), command.ini(),
                command.fin(), command.amp() / 2, 0, 0, 0, 0, 0, null).rates() : command.rates();
        double highest = 0;
        for (int i = 0; i + TractRateNotice.WINDOW_MS <= rates.length; i++) {
            double sum = 0;
            for (int j = 0; j < TractRateNotice.WINDOW_MS; j++) {
                sum += rates[i + j];
            }
            highest = Math.max(highest, sum / TractRateNotice.WINDOW_MS);
        }
        // the generator gives a rate of zero the interval of 2000 ms, half a spike per second
        assertThat(shown).isCloseTo(highest, within(0.51));
    }

    @Test
    void theDistributionDecidesTheOrder() {
        TractCards.Rule std = TractCards.rule("std");
        assertThat(std.shows("none", 20, "Gm")).isTrue();
        assertThat(std.shows("none", 20, "G")).isTrue();
        assertThat(std.shows("none", 20, "P")).isFalse();
        assertThat(TractCards.rule("orderSeries").shows("none", 20, "G")).isFalse();
        assertThat(TractCards.rule("width").shows(Field.KEEP, 20, "P")).as("a signal the screen does not know hides nothing").isTrue();
    }

    /**
     * C9, whose CM_ext fires 400 imported trains (issue #275): the fields its generator reads stay in sight and are dimmed, the
     * number of axons and the spread of the delays, which still count, are not, and no other tract is dimmed.
     */
    @Test
    void theFieldsOfTheGeneratorAreDimmedWhenTheTrainsAreImported() {
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", "legacy-imported-spike-trains.json"), Scenario.class);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
        TractCards cards = TractCards.of(editor.view("input", Map.of()), editor.tracts(), editor.tractCommands(), editor.wholeCommand());
        TractCards.Card tract = cards.on().stream().filter(TractCards.Card::imported).findFirst().orElseThrow();
        assertThat(tract.key()).isEqualTo("DT:CM_ext");
        assertThat(tract.count()).isEqualTo(400);
        assertThat(tract.trains().selected()).isEqualTo("kept");
        assertThat(java.util.stream.Stream.of(tract.process(), tract.signal(), tract.advanced()).flatMap(List::stream))
                .allSatisfy(i -> assertThat(i.cell().idle() != null).as(i.property())
                        .isEqualTo(!List.of("quantity", "synapticDelaySpread").contains(i.property())));
        assertThat(tract.process()).as("dimmed, and in sight").filteredOn(i -> i.property().equals("mean"))
                .singleElement().matches(TractCards.Item::shown);

        assertThat(java.util.stream.Stream.concat(cards.on().stream(), cards.off().stream()).filter(c -> !c.imported()))
                .hasSize(5).allSatisfy(c -> {
                    assertThat(c.trains()).isNull();
                    assertThat(java.util.stream.Stream.of(c.process(), c.signal(), c.advanced()).flatMap(List::stream))
                            .allMatch(i -> i.cell().idle() == null);
                });
    }
}
