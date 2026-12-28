package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.GatedChannel;
import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.channel.SodiumChannel;
import br.remoto.core.model.synapse.ObjectSynapseGroup;
import br.remoto.core.model.synapse.PresynapticInhibition;
import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.function.DoubleUnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The motoneurons of a row against the classes with a field for each number that they were before (issue #254), on the
 * same random pools and inputs: the same spikes, and the same bits in the potentials and in each conductance after each
 * step. The row leaves out channels at rest, groups with no synapse and motoneurons with nothing to do; none of it may
 * change a bit.
 */
class MotoneuronRowTest {

    private static final double STEP = 0.05;
    private static final double REFRACTORY = 5;

    /** The parameters of the run, which the membranes read at each step. */
    private static final class Settings implements MembraneSettings {
        double gammaCa;

        public double step() { return STEP; }
        public double stepByTwo() { return STEP / 2; }
        public double stepBySix() { return STEP / 6; }
        public double gammaCa() { return gammaCa; }
        public double motoneuronSomaRefractoryPeriod() { return REFRACTORY; }
    }

    /** The same motoneuron in the two forms. */
    private static final class Pair {
        final MotoneuronMembrane now;
        final ObjectMotoneuronMembrane before;
        final SynapseGroup[] groups = new SynapseGroup[4];
        final ObjectSynapseGroup[] groupsBefore = new ObjectSynapseGroup[4];
        final List<Synapse>[] synapses = lists();
        final List<Synapse>[] synapsesBefore = lists();
        final List<PresynapticInhibition> inhibitions = new ArrayList<>();
        int spikes;

        /** Each number is that of a motoneuron of a pool, more or less. */
        Pair(Settings settings, Random random) {
            now = new MotoneuronMembrane(settings);
            before = new ObjectMotoneuronMembrane(settings);
            double size = random.nextDouble();
            double threshold = 8 + 8 * size;
            now.setThreshold(threshold);
            before.setThreshold(threshold);
            double thresholdCa = random.nextInt(4) == 0 ? 0.5 : threshold - 5 + 4 * random.nextDouble();
            now.setThresholdCa(thresholdCa);
            before.setThresholdCa(thresholdCa);
            double capacitance = 0.05 + 0.1 * size;
            now.setCapacitanceSoma(capacitance);
            before.setCapacitanceSoma(capacitance);
            now.setCapacitanceDend(20 * capacitance);
            before.setCapacitanceDend(20 * capacitance);
            now.setGLeakSoma(0.04 + 0.1 * size);
            before.setGLeakSoma(0.04 + 0.1 * size);
            now.setGLeakDend(0.2 + 0.5 * size);
            before.setGLeakDend(0.2 + 0.5 * size);
            now.setGCoupling(0.3 + 0.5 * size);
            before.setGCoupling(0.3 + 0.5 * size);
            now.setNa(new SodiumChannel(6 + 6 * size, 120, 0.6, 22, 13, 0.5, 4));
            before.setNa(new SodiumChannel(6 + 6 * size, 120, 0.6, 22, 13, 0.5, 4));
            now.setKf(GatedChannel.fastPotassium(1 + size, -10, 0.6, 1.5, 0.1 + size));
            before.setKf(GatedChannel.fastPotassium(1 + size, -10, 0.6, 1.5, 0.1 + size));
            now.setKs(GatedChannel.slowPotassium(3 + size, -10, 0.6, 1.5, 0.02 + 0.03 * size));
            before.setKs(GatedChannel.slowPotassium(3 + size, -10, 0.6, 1.5, 0.02 + 0.03 * size));
            now.setCa(GatedChannel.calcium(0.05 + 0.1 * size, 140, 20, 0.008, 0.02 + size));
            before.setCa(GatedChannel.calcium(0.05 + 0.1 * size, 140, 20, 0.008, 0.02 + size));
            boolean sustained = random.nextBoolean();
            now.setCalciumSustained(sustained);
            before.setCalciumSustained(sustained);
            double modulation = random.nextInt(3) == 0 ? 0 : random.nextInt(2) == 0 ? 1 : 2 * random.nextDouble();
            now.setPersistentModulation(modulation);
            before.setPersistentModulation(modulation);
            for (int k = 0; k < 4; k++) {
                boolean excites = k % 2 == 0;
                double e = excites ? 70 : -16;
                double alpha = excites ? 0.5 : 0.5 + random.nextDouble();
                double beta = excites ? 2.5 : 0.4;
                groups[k] = new SynapseGroup(e, 0.2, 1, alpha, beta, false);
                groupsBefore[k] = new ObjectSynapseGroup(e, 0.2, 1, alpha, beta, false);
                int n = random.nextInt(4) == 0 ? 0 : 1 + random.nextInt(8);        // some groups have no synapse
                for (int j = 0; j < n; j++) {
                    double gmax = (k < 2 ? 0.6 : 0.1) * random.nextDouble();
                    // some spikes arrive on the grid, several at the same instant, and some before an instant already computed
                    double delay = j % 5 == 4 ? 0.01 : j % 2 == 0 ? 1 : 0.2 + 3 * random.nextDouble();
                    SynapticDynamics dynamics = switch (random.nextInt(4)) {
                        case 0 -> new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 100, 30);
                        case 1 -> new SynapticDynamics(SynapticDynamics.Kind.FACILITATING, 50, 20);
                        case 2 -> new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 300, 10, 20, 40);
                        default -> SynapticDynamics.NONE;
                    };
                    synapses[k].add(groups[k].add("s" + j, gmax, delay, dynamics));
                    synapsesBefore[k].add(groupsBefore[k].add("s" + j, gmax, delay, dynamics));
                    if (random.nextInt(4) == 0) {
                        PresynapticInhibition inhibition = new PresynapticInhibition(0.6, 1, 1, 30);
                        synapses[k].getLast().setPresynapticInhibition(inhibition);
                        synapsesBefore[k].getLast().setPresynapticInhibition(inhibition);
                        inhibitions.add(inhibition);
                    }
                }
            }
            now.setDendExcit(groups[0]);
            now.setDendInhib(groups[1]);
            now.setSomaExcit(groups[2]);
            now.setSomaInhib(groups[3]);
            before.setDendExcit(groupsBefore[0]);
            before.setDendInhib(groupsBefore[1]);
            before.setSomaExcit(groupsBefore[2]);
            before.setSomaInhib(groupsBefore[3]);
            DoubleUnaryOperator soma = random.nextInt(3) == 0 ? current(5 + 25 * random.nextDouble()) : null;
            DoubleUnaryOperator dendrite = random.nextInt(4) == 0 ? current(5 + 15 * random.nextDouble()) : null;
            now.setInjection(soma, dendrite);
            before.setInjection(soma, dendrite);
            reset();
        }

        private static DoubleUnaryOperator current(double amplitude) {
            return t -> amplitude * (1 + StrictMath.sin(t / 7)) / 2;
        }

        void reset() {
            now.reset();
            before.reset();
            for (int k = 0; k < 4; k++) {
                groups[k].reset();
                groupsBefore[k].reset();
            }
            inhibitions.forEach(PresynapticInhibition::reset);
        }

        /** Spikes of the network, and now and then one that comes up the axon to the soma. */
        void receive(double t, double rate, Random random) {
            for (int k = 0; k < 4; k++) {
                for (int j = 0; j < synapses[k].size(); j++) {
                    if (random.nextDouble() < rate) {
                        groups[k].receiveSpike(t, synapses[k].get(j));
                        groupsBefore[k].receiveSpike(t, synapsesBefore[k].get(j));
                    }
                }
            }
            for (PresynapticInhibition inhibition : inhibitions) {
                if (random.nextDouble() < rate) {
                    inhibition.receiveSpike(t);
                }
            }
            if (random.nextDouble() < 0.001) {
                now.fireSoma(t);
                before.fireSoma(t);
            }
            if (random.nextDouble() < 0.0002) {
                now.startPersistentInwardCurrent(t);
                before.startPersistentInwardCurrent(t);
            }
        }

        void stepBefore(double t) {
            before.stepDendrite(t);
            if (before.stepSoma(t)) {
                before.fireSoma(before.somaSpikeTime());
                spikes++;
            }
            before.checkPersistentInwardCurrent(t);
        }

        void compare(String where) {
            same(now.vd(), before.vd(), where, "vd");
            same(now.vs(), before.vs(), where, "vs");
            same(now.tSomaSpike(), before.tSomaSpike(), where, "the last spike");
            same(now.tDendritePIC(), before.tDendritePIC(), where, "the start of the calcium current");
            for (int k = 0; k < 4; k++) {
                same(groups[k].lastValue(), groupsBefore[k].lastValue(), where, "group " + k);
            }
            sameChannel(now.na(), before.na(), where, "sodium");
            sameChannel(now.kf(), before.kf(), where, "fast potassium");
            sameChannel(now.ks(), before.ks(), where, "slow potassium");
            sameChannel(now.ca(), before.ca(), where, "calcium");
        }

        private static void sameChannel(PulseChannel now, PulseChannel before, String where, String what) {
            same(now.lastValue(), before.lastValue(), where, what);
        }

        private static void same(double now, double before, String where, String what) {
            // 0.0 and -0.0 are different here
            if (Double.doubleToRawLongBits(now) != Double.doubleToRawLongBits(before)) {
                throw new AssertionError(where + ": " + what + " is " + now + " in the row, and was " + before
                        + ": the row changed the result, and with it every reference");
            }
        }

        @SuppressWarnings("unchecked")
        private static List<Synapse>[] lists() {
            return new List[] {new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()};
        }
    }

    private static void step(MotoneuronRow row, int i, Pair pair, double t) {
        row.stepDendrite(i, t);
        if (row.stepSoma(i, t)) {
            pair.now.fireSoma(pair.now.somaSpikeTime());
        }
        row.checkPersistentInwardCurrent(i, t);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void theRowGivesTheBitsOfTheObjects(int seed) {
        Random random = new Random(254 + seed);
        int spikes = 0;
        int silent = 0;
        for (int run = 0; run < 15; run++) {
            Settings settings = new Settings();
            settings.gammaCa = run % 3 == 0 ? 0 : 0.5 + random.nextDouble();
            List<Pair> pool = new ArrayList<>();
            int n = 2 + random.nextInt(12);
            for (int i = 0; i < n; i++) {
                pool.add(new Pair(settings, random));
            }
            MotoneuronRow row = MotoneuronRow.gather(pool.stream().map(p -> p.now).toList());
            assertThat(row.size()).isEqualTo(n);
            for (int again = 0; again < 2; again++) {         // the second time, a row that was used and reset
                double rate = 0.05 * random.nextDouble();
                for (int k = 0; k < 2000; k++) {
                    double t = STEP * k;
                    double now = k < 1200 ? rate : 0;          // and at the end back to rest
                    for (int i = 0; i < n; i++) {
                        Pair pair = pool.get(i);
                        pair.stepBefore(t);
                        step(row, i, pair, t);
                        pair.compare("run " + run + ", motoneuron " + i + " at " + t + " ms");
                        pair.receive(t, now, random);
                    }
                }
                for (Pair pair : pool) {
                    spikes += pair.spikes;
                    silent += pair.spikes == 0 ? 1 : 0;
                    pair.spikes = 0;
                    pair.reset();
                }
            }
        }
        assertThat(spikes).as("spikes in the test").isGreaterThan(200);
        assertThat(silent).as("motoneurons that did not fire").isGreaterThan(10);
    }

    /** A membrane alone, as the protocols and the characterization of a motoneuron use it. */
    @Test
    void aMotoneuronAloneGivesTheBitsOfTheObjects() {
        Random random = new Random(2540);
        for (int run = 0; run < 40; run++) {
            Settings settings = new Settings();
            settings.gammaCa = run % 3 == 0 ? 0 : 1;
            Pair pair = new Pair(settings, random);
            for (int k = 0; k < 1500; k++) {
                double t = STEP * k;
                pair.stepBefore(t);
                pair.now.stepDendrite(t);
                if (pair.now.stepSoma(t)) {
                    pair.now.fireSoma(pair.now.somaSpikeTime());
                }
                pair.now.checkPersistentInwardCurrent(t);
                pair.compare("run " + run + " at " + t + " ms");
                pair.receive(t, 0.03, random);
            }
        }
    }

    /** Each thread has its motoneurons, and they are neighbours in the arrays. */
    @Test
    void threadsThatShareARowDoNotDisturbEachOther() throws Exception {
        int threads = 4;
        int n = 32;
        int steps = 4000;
        Random random = new Random(25400);
        Settings settings = new Settings();
        settings.gammaCa = 1;
        List<Pair> pool = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            pool.add(new Pair(settings, random));
        }
        MotoneuronRow row = MotoneuronRow.gather(pool.stream().map(p -> p.now).toList());
        CountDownLatch go = new CountDownLatch(1);
        Throwable[] failure = new Throwable[threads];
        Thread[] workers = new Thread[threads];
        for (int w = 0; w < threads; w++) {
            int worker = w;
            workers[w] = new Thread(() -> {
                try {
                    go.await();
                    Random own = new Random(worker);
                    for (int k = 0; k < steps; k++) {
                        double t = STEP * k;
                        for (int i = worker; i < n; i += threads) {
                            pool.get(i).stepBefore(t);
                            step(row, i, pool.get(i), t);
                            pool.get(i).compare("motoneuron " + i + " at " + t + " ms");
                            pool.get(i).receive(t, 0.02, own);
                        }
                    }
                } catch (Throwable e) {
                    failure[worker] = e;
                }
            });
            workers[w].start();
        }
        go.countDown();
        for (Thread worker : workers) {
            worker.join();
        }
        assertThat(failure).containsOnlyNulls();
    }

    /** The row has the place of the groups there were when it was made: a synapse that came later would be lost. */
    @Test
    void aRowDoesNotTakeSynapsesThatComeLater() {
        Settings settings = new Settings();
        MotoneuronMembrane a = new MotoneuronMembrane(settings);
        MotoneuronMembrane b = new MotoneuronMembrane(settings);
        SynapseGroup group = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false);
        a.setDendExcit(group);
        MotoneuronRow.gather(List.of(a, b));

        assertThatThrownBy(() -> group.add("late", 1, 1, SynapticDynamics.NONE)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> b.setDendExcit(new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void membranesOfDifferentSettingsDoNotShareARow() {
        assertThat(MotoneuronRow.gather(List.of(new MotoneuronMembrane(new Settings()),
                new MotoneuronMembrane(new Settings())))).isNull();
        assertThat(MotoneuronRow.gather(List.of())).isNull();
    }
}
