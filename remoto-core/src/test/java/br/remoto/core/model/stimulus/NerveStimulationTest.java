package br.remoto.core.model.stimulus;

import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.signal.Modulation.Shape;
import br.remoto.core.model.stimulus.NerveStimulation.PulseSteps;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Os trens de pulsos da estimulação do nervo e a corrente injetada. */
class NerveStimulationTest {

    private static final double STEP = 0.05;
    private static final Modulation NO_SIGNAL = new Modulation(Shape.NONE, 0, 0, 0, 0, 0, 0, 0, 0);

    /** Os inícios dos pulsos (primeiro passo com intensidade) e a intensidade máxima vista. */
    private static List<Double> pulseStarts(NerveStimulation nerve, double tfin, double[] max) {
        List<Double> starts = new ArrayList<>();
        boolean on = false;
        int steps = (int) Math.round(tfin / STEP);
        for (int i = 0; i < steps; i++) {
            double t = i * STEP;
            nerve.step(t);
            double intensity = nerve.intensity();
            max[0] = Math.max(max[0], intensity);
            if (intensity > 0 && !on) {
                starts.add(t);
            }
            on = intensity > 0;
        }
        return starts;
    }

    @Test
    void semFrequenciaUmUnicoPulsoNoInicio() {
        NerveStimulation nerve = new NerveStimulation(100, 1000, 5, 0, NO_SIGNAL, false, 0, 0, 0, STEP);
        double[] max = {0};
        List<Double> starts = pulseStarts(nerve, 2000, max);
        assertThat(starts).hasSize(1);
        assertThat(starts.get(0)).isCloseTo(100, within(1e-9));
        assertThat(max[0]).isEqualTo(5);
    }

    @Test
    void pulsosNaFrequenciaDoNervo() {
        NerveStimulation nerve = new NerveStimulation(0, 1050, 5, 10, NO_SIGNAL, false, 0, 0, 0, STEP);
        double[] max = {0};
        List<Double> starts = pulseStarts(nerve, 2000, max);
        // 10 Hz até 1050 ms: pulsos a cada 100 ms, o último em 1000 ms
        assertThat(starts).hasSize(11);
        for (int k = 0; k < starts.size(); k++) {
            assertThat(starts.get(k)).isCloseTo(100.0 * k, within(STEP + 1e-9));
        }
        // fora da janela, nada
        nerve.step(1500);
        assertThat(nerve.intensity()).isZero();
    }

    @Test
    void oSinalSomaAFrequencia() {
        Modulation plus10Hz = new Modulation(Shape.CONSTANT, 0, 1000, 10, 0, 0, 0, 0, 0);
        NerveStimulation nerve = new NerveStimulation(0, 1000, 5, 10, plus10Hz, false, 0, 0, 0, STEP);
        double[] max = {0};
        List<Double> starts = pulseStarts(nerve, 1000, max);
        assertThat(starts).hasSize(20); // 20 Hz
        assertThat(nerve.period()).isEqualTo(50);
    }

    @Test
    void frequenciasLimitadas() {
        assertThat(new NerveStimulation(0, 1000, 5, 0.0005, NO_SIGNAL, false, 0, 0, 0, STEP).freq()).isZero();
        assertThat(new NerveStimulation(0, 1000, 5, 50_000, NO_SIGNAL, false, 0, 0, 0, STEP).freq()).isEqualTo(1000 / STEP);
        // sem frequência própria, o trem pareado usa a do nervo
        assertThat(new NerveStimulation(0, 1000, 5, 20, NO_SIGNAL, true, 10, 1, 0, STEP).freqPaired()).isEqualTo(20);
    }

    @Test
    void tremPareadoSomaNaIntensidade() {
        // 10 Hz; o pareado começa 50 ms depois, com amplitude 2
        NerveStimulation nerve = new NerveStimulation(0, 1000, 5, 10, NO_SIGNAL, true, 50, 2, 0, STEP);
        nerve.step(0);
        assertThat(nerve.intensity()).isEqualTo(5);
        nerve.step(50);
        assertThat(nerve.intensity()).isZero(); // o início exato do ciclo pareado fica de fora
        nerve.step(50.5);
        assertThat(nerve.intensity()).isEqualTo(2);
        nerve.step(52);
        assertThat(nerve.intensity()).isZero();
        nerve.step(150.5);
        assertThat(nerve.intensity()).isEqualTo(2);
    }

    @Test
    void correnteInjetadaSomaOSinal() {
        Modulation ramp = new Modulation(Shape.RAMP, 100, 1100, 4, 0, 200, 0, 0, 0);
        InjectedCurrent current = new InjectedCurrent(6, ramp);
        assertThat(current.value(50)).isEqualTo(6);
        assertThat(current.value(200)).isCloseTo(8, within(1e-12));
        assertThat(new InjectedCurrent(6, null).value(200)).isEqualTo(6);
    }

    /** The steps of each pulse of a train, in the order of the pulses. */
    private static List<Integer> pulseSteps(NerveStimulation nerve, double tfin) {
        List<Integer> steps = new ArrayList<>();
        boolean on = false;
        for (int i = 0; i * STEP < tfin; i++) {
            nerve.step(i * STEP);
            boolean now = nerve.intensity() > 0;
            if (now && !on) {
                steps.add(0);
            }
            if (now) {
                steps.set(steps.size() - 1, steps.get(steps.size() - 1) + 1);
            }
            on = now;
        }
        return steps;
    }

    private static NerveStimulation train(double hz, Modulation signal, PulseSteps rule) {
        return new NerveStimulation(5, 1e9, 1, hz, signal, false, 0, 0, 0, STEP, 1, rule);
    }

    /**
     * The rule of the original (issue #156), in trains of 10 pulses: 21 steps in all of them when the
     * period is a whole number of steps; otherwise the first lasts 21 and most of the others 20. The
     * numbers are those of section 14.3 of MODEL-NOTES.md.
     */
    @Test
    void inTheOriginalAPulseThatStartsBetweenTwoStepsLastsOneStepLess() {
        for (double hz : new double[] {0.1, 0.2, 0.3125, 0.5, 1, 2, 5, 10, 20, 25, 40, 50, 80, 100}) {
            assertThat(pulseSteps(train(hz, NO_SIGNAL, PulseSteps.ORIGINAL), 5 + 9500 / hz)).as("%s Hz", hz)
                    .hasSize(10).containsOnly(21);
        }
        for (double hz : new double[] {0.3, 3, 7, 15, 30, 33, 60, 70, 90}) {
            List<Integer> steps = pulseSteps(train(hz, NO_SIGNAL, PulseSteps.ORIGINAL), 5 + 9500 / hz);
            assertThat(steps).as("%s Hz", hz).hasSize(10).containsOnly(20, 21).startsWith(21, 20, 20);
        }
        // a period that changes along the train: the start can come late by more than a step
        Modulation sine = new Modulation(Shape.SINE, 0, 1e9, 5, 1, 0, 0, 0, 0);
        assertThat(pulseSteps(train(20, sine, PulseSteps.ORIGINAL), 60_000)).containsOnly(19, 20, 21).hasSize(1200);
    }

    /** With one duration for every pulse (issue #156), the same pulses start at the same steps. */
    @Test
    void everyPulseLastsTheSameStepsWhenAsked() {
        Modulation sine = new Modulation(Shape.SINE, 0, 1e9, 5, 1, 0, 0, 0, 0);
        double[] none = {0};
        for (double hz : new double[] {0.1, 0.3, 1, 3, 7, 20, 33, 60, 90, 100}) {
            for (Modulation signal : hz == 20 ? List.of(NO_SIGNAL, sine) : List.of(NO_SIGNAL)) {
                double tfin = 5 + 9500 / hz;
                List<Double> starts = pulseStarts(train(hz, signal, PulseSteps.ORIGINAL), tfin, none);
                for (PulseSteps rule : List.of(PulseSteps.FIRST, PulseSteps.WIDTH)) {
                    assertThat(pulseSteps(train(hz, signal, rule), tfin)).as("%s Hz, %s", hz, rule)
                            .hasSize(starts.size()).containsOnly(rule == PulseSteps.FIRST ? 21 : 20);
                    assertThat(pulseStarts(train(hz, signal, rule), tfin, none)).as("%s Hz, %s", hz, rule)
                            .isEqualTo(starts);
                }
            }
        }
    }

    /** On the grid, the steps of the first pulse are the train of the original, step by step. */
    @Test
    void withTheStepsOfTheFirstPulseATrainOnTheGridIsTheOriginal() {
        for (double hz : new double[] {0, 1, 5, 40}) {
            NerveStimulation original = train(hz, NO_SIGNAL, PulseSteps.ORIGINAL);
            NerveStimulation equal = train(hz, NO_SIGNAL, PulseSteps.FIRST);
            for (int i = 0; i < 100_000; i++) {
                original.step(i * STEP);
                equal.step(i * STEP);
                assertThat(equal.intensity()).isEqualTo(original.intensity());
            }
        }
    }

    /** The trains of fatigue-mg-stimulation: 13 pulses at 40 Hz a second, silent in between. */
    @Test
    void aTrainThatResumesAfterASilence() {
        Modulation silence = new Modulation(Shape.SQUARE, 310, 60000, -40, 1, 690, 0, 0, 0);
        for (PulseSteps rule : PulseSteps.values()) {
            List<Integer> steps = pulseSteps(new NerveStimulation(5, 60000, 60, 40, silence, false, 0, 0, 0, STEP, 1,
                    rule), 60000);
            assertThat(steps).as("%s", rule).hasSize(780).containsOnly(rule == PulseSteps.WIDTH ? 20 : 21);
        }
    }

    /** A pulse that starts by the end of the train lasts whole; the original cuts it at the end. */
    @Test
    void theLastPulseOfATrainLastsWhole() {
        Modulation plus60Hz = new Modulation(Shape.CONSTANT, 200, 300, 60, 0, 0, 0, 0, 0);
        List<List<Integer>> trains = new ArrayList<>();
        for (PulseSteps rule : PulseSteps.values()) {
            trains.add(pulseSteps(new NerveStimulation(100, 300, 20, 60, plus60Hz, false, 0, 0, 0, STEP, 1, rule), 600));
        }
        assertThat(trains.get(0)).hasSize(19).startsWith(21, 20, 20).endsWith(20, 20, 1);
        assertThat(trains.get(1)).hasSize(19).containsOnly(21);
        assertThat(trains.get(2)).hasSize(19).containsOnly(20);
    }

    /** The paired pulse lasts 20 steps in the original, from the step after its start. */
    @Test
    void thePairedPulseLastsAsLongAsTheMainOne() {
        for (double hz : new double[] {0.3, 1, 3}) {
            for (PulseSteps rule : PulseSteps.values()) {
                List<Integer> steps = pulseSteps(new NerveStimulation(5, 1e9, 1, hz, NO_SIGNAL, true, 50, 1, 0, STEP, 1,
                        rule), 5 + 4500 / hz);
                assertThat(steps).as("%s Hz, %s", hz, rule).hasSize(10);
                switch (rule) {
                    case ORIGINAL -> assertThat(steps).startsWith(21, 20).contains(20);
                    case FIRST -> assertThat(steps).containsOnly(21);
                    case WIDTH -> assertThat(steps).containsOnly(20);
                }
            }
        }
    }

    /** What reaches a sensory axon of 1 ms of time constant: 2.8% more charge in the first pulse of 0.3 Hz. */
    @Test
    void thePulsesOfATrainCarryTheSameChargeWhenAsked() {
        for (PulseSteps rule : PulseSteps.values()) {
            NerveStimulation nerve = train(0.3, NO_SIGNAL, rule);
            LeakyCharge axon = new LeakyCharge(1.0, STEP);
            double[] peak = new double[3];
            for (int i = 0; i < 199_000; i++) {
                nerve.step(i * STEP);
                int pulse = (int) (i * STEP / 3333);
                peak[pulse] = Math.max(peak[pulse], axon.step(nerve.intensity()));
            }
            if (rule == PulseSteps.ORIGINAL) {
                assertThat(peak[0] / peak[1]).isCloseTo(1.028, within(5e-4));
            } else {
                assertThat(peak[1]).isCloseTo(peak[0], within(1e-12));
                assertThat(peak[2]).isCloseTo(peak[0], within(1e-12));
            }
        }
    }

    /** A duração do pulso escolhida: o mesmo trem, com pulsos mais curtos ou mais longos. */
    @Test
    void duracaoDoPulsoEscolhida() {
        int[] onSteps = new int[3];
        double[] widths = {NerveStimulation.PULSE_WIDTH, 0.5, 2};
        for (int k = 0; k < widths.length; k++) {
            NerveStimulation nerve = new NerveStimulation(10, 1000, 5, 0, NO_SIGNAL, false, 0, 0, 0, STEP, widths[k]);
            for (int i = 0; i < 2000; i++) {
                nerve.step(i * STEP);
                onSteps[k] += nerve.intensity() > 0 ? 1 : 0;
            }
            assertThat(nerve.pulseWidth()).isEqualTo(widths[k]);
        }
        // de t a t + duração, inclusive (o original): 21 passos em 1 ms
        assertThat(onSteps[0]).isEqualTo(21);
        assertThat(onSteps[1]).isBetween(10, 11);
        assertThat(onSteps[2]).isBetween(40, 41);
        // o construtor antigo é o pulso de 1 ms
        NerveStimulation original = new NerveStimulation(10, 1000, 5, 0, NO_SIGNAL, false, 0, 0, 0, STEP);
        assertThat(original.pulseWidth()).isEqualTo(NerveStimulation.PULSE_WIDTH);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new NerveStimulation(10, 1000, 5, 0, NO_SIGNAL, false, 0, 0, 0, STEP, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
