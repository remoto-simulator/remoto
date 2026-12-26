package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.stimulus.InjectedCurrent;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.Current;
import br.remoto.core.simulation.ModulatingSignal;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Interneuron;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.neuron.SpinalNeuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.util.Signal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The draws of a random current injected in a neuron (engine {@code inj1}, issue #224): one value per step, held during it,
 * whatever the neuron does.
 *
 * <p>The random numbers of a run come from one sequence, so a neuron that draws more shifts the draws of all the others. Until
 * {@code inj1} the current was drawn at each evaluation of the step: 3 in the pulse membrane, and in the continuous one 4, or 12
 * where the step is divided. What divides it is an action potential, and also the noise itself: the unit below, silent under a
 * noise of 20 nA, drew 11.2 times per step. Two runs with the same seed and one parameter different then had different noises.
 *
 * <p>The draws are counted by where the sequence of the seed is after the run, so nothing is added to the engine to count them.
 */
class RandomInjectedCurrentTest {

    private static final double STEP = 0.05;
    private static final int STEPS = 6000;
    private static final double PEAK = 20;
    private static final long SEED = 5;

    /** The mean of the current is what makes the unit fire: 12 nA, against −10 nA. */
    private static final double FIRES = 12 - PEAK / 2;
    private static final double SILENT = -10 - PEAK / 2;

    @ParameterizedTest
    @CsvSource({
            "mnModelPulse, soma, random, 1", "mnModelPulse, dendrite, random, 1",
            "mnModelContinuous, soma, random, 1", "mnModelContinuous, dendrite, random, 1",
            // the draw of a gamma of whole order takes as many numbers as the order
            "mnModelPulse, soma, stochastic, 2", "mnModelContinuous, soma, stochastic, 2"})
    void aMotoneuronThatFiresDrawsAsMuchAsASilentOne(String model, String compartment, String shape, int numbers) throws Exception {
        String where = "soma".equals(compartment) ? ReMoto.somaCompartment : ReMoto.dendriteCompartment;
        Motoneuron firing = motoneuron(model);
        Motoneuron silent = motoneuron(model);

        // a current in the dendrite reaches the soma through the coupling: it takes more to fire
        int drawnFiring = numbersDrawn(firing, current(where, "soma".equals(compartment) ? FIRES : 30, shape), STEP);
        int drawnSilent = numbersDrawn(silent, current(where, SILENT - 20, shape), STEP);

        assertThat(firing.getSomaSpikeTrain()).as("the unit that is to fire").hasSizeGreaterThan(5);
        assertThat(silent.getSomaSpikeTrain()).as("the unit that is to be silent").isEmpty();
        assertThat(drawnFiring).as("the numbers drawn by the unit that fires").isEqualTo(STEPS * numbers);
        assertThat(drawnSilent).as("and by the silent one").isEqualTo(STEPS * numbers);
    }

    /** The continuous membrane takes a step of 0.1 ms in two parts or more, and it is still one draw. */
    @ParameterizedTest
    @CsvSource({"mnModelPulse, 0.1", "mnModelContinuous, 0.1", "mnModelContinuous, 0.0125"})
    void theStepDoesNotChangeTheDrawsOfAStep(String model, double step) throws Exception {
        assertThat(numbersDrawn(motoneuron(model, step), current(ReMoto.somaCompartment, FIRES, "random"), step)).isEqualTo(STEPS);
    }

    /** A lost motoneuron draws as well, so another percentage of loss leaves the noise of the ones that stay. */
    @Test
    void aLostMotoneuronDrawsTheSame() throws Exception {
        Motoneuron lost = motoneuron(ReMoto.mnModelPulse);
        lost.setLost(true);
        assertThat(numbersDrawn(lost, current(ReMoto.somaCompartment, FIRES, "random"), STEP)).isEqualTo(STEPS);
    }

    @Test
    void anInterneuronFollowsTheSameRule() throws Exception {
        Interneuron renshaw = first(network("legacy-full-model", ReMoto.mnModelPulse, STEP), Interneuron.class, ReMoto.RC);
        assertThat(numbersDrawn(renshaw, current(ReMoto.somaCompartment, FIRES, "random"), STEP)).isEqualTo(STEPS);
        assertThat(renshaw.getSomaSpikeTrain()).as("the Renshaw cell fires").isNotEmpty();
    }

    /** What the issue asks for in the end: the same seed gives the same noise to a unit that behaves otherwise. */
    @Test
    void theSameSeedGivesTheSameNoiseToAnotherMotoneuron() throws Exception {
        double[] continuous = noise(motoneuron(ReMoto.mnModelContinuous), FIRES);
        double[] silent = noise(motoneuron(ReMoto.mnModelContinuous), SILENT);
        double[] pulse = noise(motoneuron(ReMoto.mnModelPulse), FIRES);

        assertThat(silent).as("the noise of a silent unit").containsExactly(continuous);
        assertThat(pulse).as("the noise of the pulse membrane").containsExactly(continuous);
        assertThat(Arrays.stream(continuous).boxed().toList()).as("a value per step, between 0 and the peak").hasSize(200)
                .doesNotHaveDuplicates().allSatisfy(v -> assertThat(v).isBetween(0.0, PEAK));
    }

    /** Only the times decide whether a step draws: those that the window of the signal reaches, even if it is shorter than a step. */
    @ParameterizedTest
    @CsvSource({"100, 150, 1002", "100.02, 100.021, 1", "0, 0, 1", "-10, -5, 0"})
    void onlyTheStepsOfTheWindowDraw(double tini, double tfin, int expected) throws Exception {
        for (double imax : new double[] {FIRES, SILENT}) {
            Current current = current(ReMoto.somaCompartment, imax, "random");
            current.getSignal().setTini(tini);
            current.getSignal().setTfin(tfin);
            assertThat(numbersDrawn(motoneuron(ReMoto.mnModelContinuous), current, STEP)).as("with an amplitude of %s nA", imax)
                    .isEqualTo(expected);
        }
    }

    /** The other shapes go on being evaluated at each instant, and draw nothing. */
    @ParameterizedTest
    @EnumSource(value = Modulation.Shape.class, mode = EnumSource.Mode.EXCLUDE, names = {"RANDOM", "STOCHASTIC_GAMMA", "SERIES", "UNDEFINED"})
    void theOtherShapesFollowTheTime(Modulation.Shape shape) {
        InjectedCurrent current = new InjectedCurrent(3, new Modulation(shape, 10, 40, 5, 20, 10, 1, 3, 0.5));
        Rng.seed(SEED);
        try {
            double drawn = current.draw(20, 20.05);
            for (double t = 5; t < 45; t += 0.013) {
                assertThat(current.value(t, drawn)).as("%s at %s ms", shape, t).isEqualTo(current.value(t));
            }
            assertThat(Rng.random()).as("nothing was drawn").isEqualTo(new Random(SEED).nextDouble());
        } finally {
            Rng.reset();
        }
    }

    private static Current current(String compartment, double imax, String shape) {
        ModulatingSignal signal = new ModulatingSignal(ReMoto.S, ReMoto.SOL);
        signal.setCdSignal(shape);
        signal.setTini(0);
        signal.setTfin(STEPS);
        signal.setAmp("random".equals(shape) ? PEAK : PEAK / 4);
        signal.setWidth(2);     // the order of the gamma
        return new Current(ReMoto.SOL, ReMoto.S, compartment, true, imax, STEP, signal);
    }

    /** Runs the neuron alone for {@link #STEPS} steps and gives how many numbers left the sequence of the seed. */
    private static int numbersDrawn(SpinalNeuron neuron, Current current, double step) {
        neuron.setCurrent(current);
        double[] next = new double[4];
        Rng.seed(SEED);
        try {
            for (int i = 0; i < STEPS; i++) {
                neuron.atualize(i * step);
            }
            for (int i = 0; i < next.length; i++) {
                next[i] = Rng.random();
            }
        } finally {
            Rng.reset();
        }
        double[] sequence = new Random(SEED).doubles(20L * STEPS).toArray();
        for (int drawn = 0; drawn + next.length <= sequence.length; drawn++) {
            if (Arrays.equals(sequence, drawn, drawn + next.length, next, 0, next.length)) {
                return drawn;
            }
        }
        throw new AssertionError("more than " + sequence.length + " numbers drawn");
    }

    /** The random part of the current of each of the first 200 steps, as the unit stores it. */
    private static double[] noise(Motoneuron mn, double imax) {
        mn.setStoredSignals(true);
        numbersDrawn(mn, current(ReMoto.somaCompartment, imax, "random"), STEP);
        double[] noise = new double[200];
        int n = 0;
        for (Signal signal : mn.getSignalStore()) {
            if (ReMoto.inj.equals(signal.getType()) && n < noise.length) {
                noise[n++] = Math.round((signal.getValue() - imax) * 1e9) / 1e9;
            }
        }
        assertThat(n).as("the steps with the current stored").isEqualTo(noise.length);
        return noise;
    }

    private static Motoneuron motoneuron(String model) throws Exception {
        return motoneuron(model, STEP);
    }

    /** The first S unit of the soleus of the public scenario with the continuous membrane, alone, with the membrane given. */
    private static Motoneuron motoneuron(String model, double step) throws Exception {
        Motoneuron mn = first(network("legacy-bistability", model, step), Motoneuron.class, ReMoto.S);
        mn.reset();
        return mn;
    }

    private static <T extends Neuron> T first(Neuron[][] neurons, Class<T> kind, String type) {
        for (Neuron[] nucleus : neurons) {
            for (Neuron neuron : nucleus == null ? new Neuron[0] : nucleus) {
                if (kind.isInstance(neuron) && type.equals(neuron.getType())) {
                    return kind.cast(neuron);
                }
            }
        }
        throw new AssertionError("no " + type + " in the scenario");
    }

    private static Neuron[][] network(String id, String model, double step) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setCdMotoneuronModel(model);
        conf.setStep(step);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(1);
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        return neurons;
    }
}
