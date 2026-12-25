package br.remoto.core.model.neuron;

import br.remoto.core.model.neuron.AfferentFiber.Kind;
import br.remoto.core.model.random.Rng;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** O axônio das fibras aferentes: estímulo do nervo, refratário, condução e disparo pelo receptor. */
class AfferentFiberTest {

    private static final double STEP = 0.05;
    private static final double REFRACTORY = 1.5;

    private static final AfferentSettings SETTINGS = settings(REFRACTORY);

    private static AfferentSettings settings(double refractory) {
        return new AfferentSettings() {
            public double step() {
                return STEP;
            }

            public double afferentAxonRefractoryPeriod() {
                return refractory;
            }
        };
    }

    private final List<Double> delivered = new ArrayList<>();
    /** The instant of the step of {@link #run}, for the receptors that fire at a given time. */
    private double now;

    @BeforeEach
    void seed() {
        Rng.seed(3);
    }

    @AfterEach
    void unseed() {
        Rng.reset();
    }

    private AfferentFiber fiber(Kind kind) {
        AfferentFiber fiber = new AfferentFiber(kind, SETTINGS, delivered::add);
        fiber.setAxonThreshold(10);
        // 0,6 m até a medula a 60 m/s: 10 ms
        fiber.setLatency(60, 0.6, 0.12);
        fiber.reset();
        return fiber;
    }

    private void run(AfferentFiber fiber, double tfin, java.util.function.DoubleUnaryOperator stimulus) {
        int steps = (int) Math.round(tfin / STEP);
        for (int i = 0; i < steps; i++) {
            double t = i * STEP;
            now = t;
            fiber.deliver(t);
            fiber.generate(t, stimulus.applyAsDouble(t));
        }
    }

    @Test
    void oResetSorteiaOsLimiaresDosTresTipos() {
        Rng.seed(11);
        fiber(Kind.IA);
        Random same = new Random(11);
        for (int i = 0; i < 25 + 30 + 400; i++) {
            same.nextDouble();
        }
        assertThat(Rng.random()).isEqualTo(same.nextDouble());
    }

    @Test
    void latenciasArredondadasParaOPasso() {
        AfferentFiber fiber = fiber(Kind.OTHER);
        assertThat(fiber.latencyStimulusSpinal()).isCloseTo(10, within(1e-9));
        assertThat(fiber.latencyStimulusEndPlate()).isCloseTo(2, within(1e-9));
    }

    @Test
    void oEstimuloDoNervoChegaAMedulaDepoisDaLatencia() {
        AfferentFiber fiber = fiber(Kind.OTHER);
        // um pulso de 1 ms em t = 5 ms acima do limiar
        run(fiber, 100, t -> t >= 5 && t <= 6 ? 12 : 0);
        assertThat(fiber.axonSpikes()).hasSize(1);
        assertThat(fiber.axonSpikes()[0]).isCloseTo(5, within(1e-9));
        assertThat(delivered).hasSize(1);
        assertThat(delivered.get(0)).isCloseTo(15.05, within(1e-9));
    }

    @Test
    void abaixoDoLimiarDoNervoNaoDispara() {
        AfferentFiber fiber = fiber(Kind.OTHER);
        run(fiber, 100, t -> 9.9);
        assertThat(fiber.axonSpikes()).isEmpty();
    }

    @Test
    void estimuloContinuoDisparaACadaRefratario() {
        AfferentFiber fiber = fiber(Kind.OTHER);
        run(fiber, 100, t -> 20);
        double[] spikes = fiber.axonSpikes();
        assertThat(spikes.length).isBetween(60, 68);
        for (int i = 1; i < spikes.length; i++) {
            assertThat(spikes[i] - spikes[i - 1]).isGreaterThan(REFRACTORY);
        }
    }

    @Test
    void oReceptorAcimaDoRecrutamentoDisparaNaTaxaDoExcesso() {
        AfferentFiber fiber = fiber(Kind.IA);
        fiber.setRecruitmentThreshold(10);
        fiber.setFiringRate(() -> 50);
        run(fiber, 20_000, t -> 0);
        // (50 − 10) + 5 Hz: 22.2 ms to integrate the threshold and 1.5 ms of refractory period, counted
        // from the spike of the receptor: about 840 spikes in 20 s
        assertThat(fiber.axonSpikes().length).isBetween(800, 885);
    }

    /**
     * The electrode only stimulates and records (issue #220): with the same draws, the train of the receptor
     * is the same wherever it is, and passes the electrode later by the conduction time. The original also
     * waited for the spike to get there: at 50 Hz, 35.6 spikes/s in the Ia with the electrode at 0.2 m.
     */
    @Test
    void theRateDoesNotDependOnThePositionOfTheElectrode() {
        for (Kind kind : List.of(Kind.IA, Kind.IB, Kind.II)) {
            double velocity = kind == Kind.II ? 32.5 : 64.5;
            double[] atTheReceptor = receptorTrain(kind, velocity, 0);
            // 45 Hz and the 5 Hz of the fibre: 20 ms to integrate the threshold and 5 of refractory period
            assertThat(atTheReceptor.length / 20.0).as("%s, spikes/s", kind).isCloseTo(40, within(1.2));
            for (double distance : new double[] {0.05, 0.2, 0.6}) {
                double[] passing = receptorTrain(kind, velocity, distance);
                double latency = Math.round(distance / velocity * 1000 / STEP) * STEP;
                assertThat(atTheReceptor.length - passing.length)
                        .as("%s at %s m: only what is on the way at the end is missing", kind, distance).isBetween(0, 4);
                for (int i = 0; i < passing.length; i++) {
                    assertThat(passing[i] - latency).isCloseTo(atTheReceptor[i], within(1e-6));
                }
            }
        }
    }

    /** The passages at the electrode, in 20 s, of a receptor at 45 Hz with the refractory period of the scenarios. */
    private static double[] receptorTrain(Kind kind, double velocity, double distance) {
        Rng.seed(7);
        AfferentFiber fiber = new AfferentFiber(kind, settings(5), t -> { });
        fiber.setLatency(velocity, 0.6, distance);
        fiber.reset();
        fiber.setFiringRate(() -> 45);
        for (int i = 0; i * STEP < 20_000; i++) {
            fiber.generate(i * STEP, 0);
        }
        return fiber.axonSpikes();
    }

    /**
     * A stimulus while a spike of the receptor comes to the electrode (issue #220): the axon there is at rest
     * and fires. The spike that goes back meets the one that comes, and both stop. The original ignored the
     * stimulus, and the spinal cord got the spike of the receptor, later.
     */
    @Test
    void aStimulusAnnihilatesTheSpikeOnTheWayToTheElectrode() {
        // the receptor at 20 ms, 2 ms from the electrode; the stimulus at 21 ms
        assertThat(passages(2, List.of(20.0, 30.0), 21.0)).containsExactly(21.0, 32.0);
        assertThat(delivered).hasSize(2);
        assertThat(delivered.get(0)).isCloseTo(31.05, within(1e-6));
        // the receptor is only refractory to its own spike: 1.55 ms later it fires again
        assertThat(passages(2, List.of(20.0, 21.55), 21.0)).containsExactly(21.0, 23.55);
    }

    /** The stimulus first, and the receptor before the spike gets to it: they meet too, and only one goes on. */
    @Test
    void aSpikeOfTheReceptorAnnihilatesTheOneThatComesFromTheStimulus() {
        assertThat(passages(2, List.of(21.0, 30.0), 20.0)).containsExactly(20.0, 32.0);
    }

    /** With no spike to meet, the one of the stimulus gets to the receptor and leaves it refractory. */
    @Test
    void theSpikeOfTheStimulusLeavesTheReceptorRefractory() {
        // it gets there at 22 ms, and the refractory period goes to 23.5
        assertThat(passages(2, List.of(23.0), 20.0)).containsExactly(20.0);
        assertThat(passages(2, List.of(23.6), 20.0)).containsExactly(20.0, 25.6);
    }

    /** A spike of the receptor that has passed the electrode leaves the axon there refractory to the stimulus. */
    @Test
    void theSpikeThatPassedLeavesTheAxonRefractoryToTheStimulus() {
        assertThat(passages(2, List.of(20.0), 22.0)).containsExactly(22.0);
        assertThat(passages(2, List.of(20.0), 23.0)).containsExactly(22.0);
        assertThat(passages(2, List.of(20.0), 23.6)).containsExactly(22.0, 23.6);
    }

    /** On a long or slow way there may be more than one spike: each stimulus stops one, the nearest. */
    @Test
    void aStimulusStopsOnlyTheFirstSpikeItMeets() {
        assertThat(passages(8, List.of(20.0, 23.0, 26.0), 27.0)).containsExactly(27.0, 31.0, 34.0);
        assertThat(passages(8, List.of(27.0), 20.0, 23.0)).containsExactly(20.0, 23.0);
    }

    /** With the node of Ranvier, the spike of the receptor on the way stops too: one spike goes to the cord. */
    @Test
    void withTheNodeOfRanvierTheSpikesAlsoAnnihilate() {
        AfferentFiber fiber = receptorAt(2, List.of(20.0));
        fiber.useAxonNode();
        run(fiber, 60, t -> t > 20.45 && t < 21.45 ? 30 : 0);
        assertThat(fiber.axonSpikes()).hasSize(1);
        assertThat(fiber.axonSpikes()[0]).isBetween(20.5, 21.5);
        assertThat(delivered).hasSize(1);
    }

    /**
     * The spikes at the electrode of an Ia fibre whose receptor fires at the given instants, if it is not
     * refractory, with a stimulus of one step at each of {@code stimuli} (ms), all rounded to the step.
     */
    private List<Double> passages(double latency, List<Double> receptor, double... stimuli) {
        delivered.clear();
        AfferentFiber fiber = receptorAt(latency, receptor);
        run(fiber, 60, t -> java.util.Arrays.stream(stimuli).anyMatch(s -> Math.abs(t - s) < STEP / 2) ? 30 : 0);
        return java.util.Arrays.stream(fiber.axonSpikes()).mapToObj(t -> Math.round(t / STEP) * 5 / 100.0).toList();
    }

    private AfferentFiber receptorAt(double latency, List<Double> instants) {
        AfferentFiber fiber = fiber(Kind.IA);
        fiber.setLatency(60, 0.6, latency * 60 / 1000);
        // a rate that passes any threshold in one step, at those steps only
        fiber.setFiringRate(() -> instants.stream().anyMatch(r -> Math.abs(now - r) < STEP / 2) ? 1e7 : 0);
        return fiber;
    }

    @Test
    void oReceptorAbaixoDoRecrutamentoNaoDispara() {
        AfferentFiber fiber = fiber(Kind.II);
        fiber.setRecruitmentThreshold(60);
        fiber.setFiringRate(() -> 50);
        run(fiber, 2_000, t -> 0);
        assertThat(fiber.axonSpikes()).isEmpty();
    }
    @Test
    void comOrdemEscolhidaOResetSorteiaOLimiarDoTipoComEla() {
        Rng.seed(11);
        AfferentFiber fiber = new AfferentFiber(Kind.IB, SETTINGS, delivered::add, 4);
        fiber.reset();
        Random same = new Random(11);
        for (int i = 0; i < 25 + 4 + 400; i++) { // os outros dois sorteios continuam os do original
            same.nextDouble();
        }
        assertThat(Rng.random()).isEqualTo(same.nextDouble());
        assertThat(fiber.gammaOrder()).isEqualTo(4);
    }

    @Test
    void ordemZeroEhADoOriginal() {
        Rng.seed(5);
        AfferentFiber original = fiber(Kind.II);
        original.setFiringRate(() -> 50);
        run(original, 2_000, t -> 0);

        Rng.seed(5);
        AfferentFiber zero = new AfferentFiber(Kind.II, SETTINGS, t -> { }, 0);
        zero.setAxonThreshold(10);
        zero.setLatency(60, 0.6, 0.12);
        zero.reset();
        zero.setFiringRate(() -> 50);
        run(zero, 2_000, t -> 0);

        assertThat(zero.axonSpikes()).isEqualTo(original.axonSpikes()).isNotEmpty();
    }

    /** Com a taxa constante, a ordem maior deixa os intervalos mais regulares. */
    @Test
    void ordemMaiorDeixaODisparoMaisRegular() {
        double irregular = cv(1);
        double regular = cv(100);
        assertThat(irregular).isGreaterThan(0.6);
        assertThat(regular).isLessThan(0.15);
    }

    private double cv(int order) {
        AfferentFiber fiber = new AfferentFiber(Kind.IA, SETTINGS, t -> { }, order);
        fiber.setAxonThreshold(10);
        fiber.setLatency(60, 0.6, 0.12);
        fiber.reset();
        fiber.setFiringRate(() -> 50);
        run(fiber, 20_000, t -> 0);
        double[] spikes = fiber.axonSpikes();
        double[] isi = new double[spikes.length - 1];
        for (int i = 1; i < spikes.length; i++) {
            isi[i - 1] = spikes[i] - spikes[i - 1];
        }
        double mean = java.util.Arrays.stream(isi).average().orElseThrow();
        double var = java.util.Arrays.stream(isi).map(x -> (x - mean) * (x - mean)).sum() / (isi.length - 1);
        return Math.sqrt(var) / mean;
    }

    @Test
    void ordemNegativaEhRecusada() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new AfferentFiber(Kind.IA, SETTINGS, t -> { }, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
