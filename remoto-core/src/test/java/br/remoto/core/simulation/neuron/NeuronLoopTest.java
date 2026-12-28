package br.remoto.core.simulation.neuron;

import br.remoto.core.model.channel.GatedChannel;
import br.remoto.core.model.channel.SodiumChannel;
import br.remoto.core.model.neuron.AxonSegment;
import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
import br.remoto.core.simulation.Current;
import br.remoto.core.simulation.ModulatingSignal;
import br.remoto.core.simulation.Nerve;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.util.Signal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * The loop that leaves the object of a motoneuron alone when only its membrane has something to do (issue #254)
 * against the call of {@link Neuron#atualize} for each neuron, on two copies of the same random network: the same
 * spikes in the soma and in the terminal, the same signals stored and the same bits in the potentials.
 */
class NeuronLoopTest {

    private static final double STEP = 0.05;

    /** A network with every reason to look at the whole neuron, made twice from the same seed. */
    private static final class Network {
        final Miscellaneous misc = new Miscellaneous();
        final Nerve nerve;
        final Neuron[] neurons;
        final SynapseGroup[] input;
        final Random spikes;

        Network(int seed) {
            Random random = new Random(seed);
            spikes = new Random(seed + 1000);
            misc.setStep(STEP);
            misc.setStepByTwo(STEP / 2);
            misc.setStepBySix(STEP / 6);
            misc.setGammaCa(seed % 2);
            misc.setMnSomaRefractoryPeriod(5);
            misc.setMnAxonRefractoryPeriod(5);
            misc.setRcSomaRefractoryPeriod(1.5);
            nerve = nerve();
            neurons = new Neuron[24];
            input = new SynapseGroup[neurons.length];
            for (int i = 0; i < neurons.length; i++) {
                neurons[i] = i % 8 == 7 ? interneuron(i, random) : motoneuron(i, random);
            }
            for (int i = 0; i < neurons.length; i++) {
                input[i] = ((SpinalNeuron) neurons[i]).getSomaExcitSynapses();
                input[i].add("command", 0.25, 1, SynapticDynamics.NONE);
                // each neuron drives one that was already updated in the step and one that was not, and the delay is
                // shorter than the step: the order of the loop shows
                for (int to : new int[] {(i + 5) % neurons.length, (i + neurons.length - 3) % neurons.length}) {
                    SynapseGroup group = ((SpinalNeuron) neurons[to]).getSomaInhibSynapses();
                    group.add(neurons[i].getSynapseKey(), 0.02, 0.01, SynapticDynamics.NONE);
                    neurons[i].getTransmittingSynapses().add(group);
                }
            }
            for (Neuron neuron : neurons) {
                neuron.reset();
            }
        }

        private static Nerve nerve() {
            NerveVO vo = new NerveVO();
            vo.setCdNerve("PTN");
            vo.setActive(true);
            vo.setTini(20);
            vo.setTfin(120);
            vo.setAmp(20);
            vo.setFreq(40);
            vo.setSignal(new ModulatingSignal());
            return new Nerve(vo, STEP);
        }

        private Motoneuron motoneuron(int i, Random random) {
            Motoneuron neuron = new Motoneuron(reference(ReMoto.MN), i, i + 1, misc);
            double size = random.nextDouble();
            common(neuron, 8 + 8 * size, 0.05 + 0.1 * size, 0.04 + 0.1 * size, size);
            neuron.setThresholdCa(4 + 8 * size);
            neuron.setCapacitanceDend(1 + 2 * size);
            neuron.setGLeakDend(0.2 + 0.5 * size);
            neuron.setGCoupling(0.3 + 0.5 * size);
            neuron.setGCa(GatedChannel.calcium(0.05 + 0.1 * size, 140, 20, 0.008, 0.02 + size));
            ((MotoneuronMembrane) neuron.membrane()).setCalciumSustained(i % 2 == 0);
            neuron.setAxonThreshold(10 + 15 * random.nextDouble());
            if (i % 6 == 5) {
                neuron.setLatencies(50, 0.8, 0.1, new AxonSegment(0.2, 0.3, 0.5), true);
            } else {
                neuron.setLatencies(40 + 20 * size, 0.8, 0.1);
            }
            switch (random.nextInt(7)) {
                case 0 -> neuron.setLost(true);
                case 1 -> neuron.setStoredSignals(true);
                case 2 -> neuron.setCurrent(current(ReMoto.somaCompartment, 20));
                case 3 -> neuron.setCurrent(current(ReMoto.dendriteCompartment, 15));
                case 4 -> neuron.setFasciculation(30, random.nextBoolean(), new Random(i));
                default -> { }          // nothing but the membrane, until it fires or the nerve is stimulated
            }
            if (random.nextInt(3) > 0) {
                neuron.setNerve(nerve);
            }
            if (random.nextInt(3) == 0) {
                neuron.setRecurrentDischarge(0.5, new Random(i));
            }
            return neuron;
        }

        private Interneuron interneuron(int i, Random random) {
            Interneuron neuron = new Interneuron(reference(ReMoto.IN), i, i + 1, misc);
            common(neuron, 10, 0.02, 0.03, random.nextDouble());
            return neuron;
        }

        private static NeuronVO reference(String category) {
            NeuronVO reference = new NeuronVO();
            reference.setCategory(category);
            reference.setType("S");
            reference.setCdNucleus("SOL");
            return reference;
        }

        private static void common(SpinalNeuron neuron, double threshold, double capacitance, double leak, double size) {
            neuron.setThreshold(threshold);
            neuron.setCapacitanceSoma(capacitance);
            neuron.setGLeakSoma(leak);
            neuron.setGNa(new SodiumChannel(6 + 6 * size, 120, 0.6, 22, 13, 0.5, 4));
            neuron.setGKf(GatedChannel.fastPotassium(1 + size, -10, 0.6, 1.5, 0.1 + size));
            neuron.setGKs(GatedChannel.slowPotassium(3 + size, -10, 0.6, 1.5, 0.02 + 0.03 * size));
            neuron.setDendExcitSynapses(new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false));
            neuron.setDendInhibSynapses(new SynapseGroup(-16, 0.2, 1, 0.5, 2.5, false));
            neuron.setSomaExcitSynapses(new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false));
            neuron.setSomaInhibSynapses(new SynapseGroup(-16, 0.2, 1, 0.5, 2.5, false));
        }

        private static Current current(String compartment, double amplitude) {
            return new Current("SOL", "S", compartment, true, amplitude, STEP, null);
        }

        /** The commands of the step, to about a third of the neurons: the others only fire by the nerve. */
        void receive(double t) {
            for (int i = 0; i < neurons.length; i++) {
                if (spikes.nextDouble() < 0.05 && i % 3 == 0) {
                    input[i].receiveSpike(t, input[i].synapse("command"));
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void theLoopDoesWhatUpdatingEachNeuronDoes(int seed) {
        Network each = new Network(seed);
        Network looped = new Network(seed);
        for (int run = 0; run < 2; run++) {             // the second time, the same network again after a reset
            NeuronLoop loop = new NeuronLoop(looped.neurons);
            assertThat(loop.size()).isEqualTo(each.neurons.length);
            for (int k = 0; k < 4000; k++) {
                double t = STEP * k;
                each.receive(t);
                looped.receive(t);
                each.nerve.atualize(t);
                looped.nerve.atualize(t);
                for (int n = 0; n < loop.size(); n++) {
                    each.neurons[n].atualize(t);
                    loop.atualize(n, t);
                }
                // the nerve has an end, as the one of a scenario that is turned off
                boolean on = t < 150;
                each.nerve.setActive(on);
                looped.nerve.setActive(on);
                for (int n = 0; n < loop.size(); n++) {
                    SpinalNeuron a = (SpinalNeuron) each.neurons[n];
                    SpinalNeuron b = (SpinalNeuron) looped.neurons[n];
                    if (Double.doubleToRawLongBits(a.getVs()) != Double.doubleToRawLongBits(b.getVs())
                            || Double.doubleToRawLongBits(a.getVd()) != Double.doubleToRawLongBits(b.getVd())) {
                        throw new AssertionError("neuron " + n + " at " + t + " ms: vs " + b.getVs() + " and vd " + b.getVd()
                                + " in the loop, " + a.getVs() + " and " + a.getVd() + " neuron by neuron");
                    }
                }
            }
            int somaSpikes = 0;
            int terminalSpikes = 0;
            for (int n = 0; n < loop.size(); n++) {
                SpinalNeuron a = (SpinalNeuron) each.neurons[n];
                SpinalNeuron b = (SpinalNeuron) looped.neurons[n];
                assertThat(b.getSomaSpikeTrain()).as("soma of %s", b.getCd()).isEqualTo(a.getSomaSpikeTrain());
                assertThat(b.getTerminalSpikeTrain()).as("terminal of %s", b.getCd()).isEqualTo(a.getTerminalSpikeTrain());
                assertThat(signals(b)).as("signals of %s", b.getCd()).isEqualTo(signals(a));
                somaSpikes += a.getSomaSpikeTrain().size();
                terminalSpikes += a.getTerminalSpikeTrain().size();
            }
            assertThat(somaSpikes).as("spikes of the soma").isGreaterThan(20);
            assertThat(terminalSpikes).as("spikes that reached the muscle").isGreaterThan(20);
            for (Network network : List.of(each, looped)) {
                for (int n = 0; n < network.neurons.length; n++) {
                    network.neurons[n].reset();
                    for (SynapseGroup group : groups((SpinalNeuron) network.neurons[n])) {
                        group.reset();
                    }
                }
                network.nerve.setActive(true);
            }
        }
    }

    /** A run that stops says which motoneuron it was and why, in the same words (issue #219). */
    @Test
    void anErrorHasTheMessageOfTheNeuron() {
        String[] messages = new String[2];
        for (int way = 0; way < 2; way++) {
            Network network = new Network(3);
            Motoneuron neuron = Arrays.stream(network.neurons)
                    .filter(n -> n instanceof Motoneuron m && m.onlyMembrane()).map(n -> (Motoneuron) n).findFirst().orElseThrow();
            neuron.setGKs(GatedChannel.slowPotassium(Double.NaN, -10, 0.6, 1.5, 0.02));
            NeuronLoop loop = way == 0 ? null : new NeuronLoop(new Neuron[] {neuron});
            Throwable thrown = catchThrowable(() -> {
                if (loop == null) {
                    neuron.atualize(0);
                } else {
                    loop.atualize(0, 0);
                }
            });
            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining(neuron.getCd())
                    .hasMessageContaining("MN.atualizeSoma").hasMessageContaining("NaN conductance");
            messages[way] = thrown.getMessage();
        }
        assertThat(messages[1]).isEqualTo(messages[0]);
    }

    private static List<SynapseGroup> groups(SpinalNeuron neuron) {
        return List.of(neuron.getDendExcitSynapses(), neuron.getDendInhibSynapses(),
                neuron.getSomaExcitSynapses(), neuron.getSomaInhibSynapses());
    }

    private static List<String> signals(SpinalNeuron neuron) {
        List<String> signals = new ArrayList<>();
        for (int i = 0; i < neuron.getSignalStore().size(); i++) {
            Signal signal = neuron.getSignalStore().get(i);
            signals.add(signal.getType() + " " + signal.getValue() + " at " + signal.getTime());
        }
        return signals;
    }
}
