package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.neuron.Interneuron;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.neuron.SpinalNeuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.Nucleus;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The synaptic noise of the motoneurons ({@code excitatory_MN} and {@code inhibitory_MN}) and of the
 * Renshaw cells ({@code excitatory_RC}, {@code inhibitory_RC} and their spontaneous firing; issue #168,
 * engine {@code nsw1}): {@code NeuralTractFactory}
 * makes, for each motoneuron and each Renshaw cell, a generator of its own of each type that is on, and
 * each generator is to reach that neuron alone. The original wired a motoneuron to the generator at its
 * own place in its nucleus, counted among the generators of every nucleus, and a Renshaw cell to every
 * generator with its index: with more than one nucleus the motoneurons of the second and later nuclei
 * took the generators of the first, and the Renshaw cells of each nucleus those of the other.
 *
 * <p>The map is read from the model the engine builds before its first step: for each generator, the
 * neurons that own the synapse groups it transmits to.
 */
class NoiseWiringTest {

    /** The triceps surae with the excitatory noise: SOL 900, MG 600 and LG 260 motoneurons. */
    private static final String THREE_NUCLEI = "legacy-identification-triceps-20-hz";

    /** Four motor nuclei and the Renshaw cells of two, with their spontaneous firing. */
    private static final String FULL_MODEL = "legacy-full-model";

    @Test
    void eachMotoneuronOfEachNucleusHasTheExcitatoryNoiseMadeForIt() throws Exception {
        Wiring w = wiring(THREE_NUCLEI, false);

        assertThat(w.receivers).hasSize(900 + 600 + 260);
        assertThat(w.generators()).as("one generator per motoneuron").isEqualTo(1760);
        assertThat(w.badGenerators()).as("generators that do not reach their own neuron alone").isEmpty();
        assertThat(w.badReceivers(1)).as("motoneurons without exactly one generator").isEmpty();
    }

    @Test
    void withBothNoisesEachMotoneuronHasOneOfEach() throws Exception {
        Wiring w = wiring(THREE_NUCLEI, true);

        assertThat(w.generators()).as("two generators per motoneuron").isEqualTo(2 * 1760);
        assertThat(w.badGenerators()).as("generators that do not reach their own neuron alone").isEmpty();
        assertThat(w.badReceivers(2)).as("motoneurons without exactly two generators").isEmpty();
        assertThat(w.typesPerReceiver()).as("the types each motoneuron receives")
                .containsOnlyKeys(ReMoto.NoiseExcitatoryMN + "+" + ReMoto.NoiseInhibitoryMN);
    }

    @Test
    void eachRenshawCellHasTheSpontaneousFiringMadeForIt() throws Exception {
        Wiring w = wiring(FULL_MODEL, false);

        List<SpinalNeuron> renshaw = w.receivers.stream().filter(n -> n instanceof Interneuron).toList();
        assertThat(renshaw).as("Renshaw cells of IN_ext and IN_flex").hasSize(700);
        assertThat(w.generators()).as("one spontaneous firing per Renshaw cell").isEqualTo(700);
        assertThat(w.badGenerators()).as("generators that do not reach their own neuron alone").isEmpty();
        assertThat(w.badReceivers(1).keySet()).as("Renshaw cells without exactly one generator")
                .noneMatch(k -> k.startsWith("IN_"));
    }

    /** Every noise on: both of the motoneurons, and both of the Renshaw cells, which no public scenario has. */
    @Test
    void inTheFullModelEveryNeuronHasItsOwnGenerators() throws Exception {
        Wiring w = wiring(FULL_MODEL, true, true);

        long motoneurons = w.receivers.stream().filter(n -> n instanceof Motoneuron).count();
        assertThat(motoneurons).as("SOL, MG, LG and TA").isEqualTo(900 + 600 + 260 + 350);
        assertThat(w.generators()).as("two per motoneuron, three per Renshaw cell").isEqualTo(2 * motoneurons + 3 * 700);
        assertThat(w.badGenerators()).as("generators that do not reach their own neuron alone").isEmpty();
        Map<String, Integer> bad = w.badReceivers(2);
        assertThat(bad).as("motoneurons without two generators, Renshaw cells without three")
                .allSatisfy((k, c) -> assertThat(k.startsWith("IN_") && c == 3).as(k + " " + c).isTrue());
        assertThat(bad).hasSize(700);
    }

    /** What reaches each motoneuron and Renshaw cell, and the neuron each generator was made for. */
    private record Wiring(List<SpinalNeuron> receivers, Map<Neuron, List<SpinalNeuron>> targets,
                          Map<Neuron, String> owner) {

        long generators() {
            return owner.size();
        }

        /** The neurons that do not receive exactly {@code expected} generators, as "nucleus index: count". */
        Map<String, Integer> badReceivers(int expected) {
            Map<SpinalNeuron, Integer> count = new IdentityHashMap<>();
            receivers.forEach(n -> count.put(n, 0));
            targets.values().forEach(ns -> ns.forEach(n -> count.merge(n, 1, Integer::sum)));
            Map<String, Integer> bad = new TreeMap<>();
            count.forEach((n, c) -> {
                if (c != expected) {
                    bad.put(String.format("%s %04d", n.getCdNucleus(), n.getIndex()), c);
                }
            });
            return bad;
        }

        /** How many neurons receive each set of generator types, as "type+type": count. */
        Map<String, Integer> typesPerReceiver() {
            Map<SpinalNeuron, List<String>> types = new IdentityHashMap<>();
            targets.forEach((noise, ns) -> ns.forEach(n -> types.computeIfAbsent(n, k -> new ArrayList<>()).add(noise.getType())));
            Map<String, Integer> sets = new TreeMap<>();
            types.values().forEach(t -> sets.merge(String.join("+", t.stream().sorted().toList()), 1, Integer::sum));
            return sets;
        }

        /** The generators that reach any neuron but the one they were made for, or more than one, or none. */
        Map<String, String> badGenerators() {
            Map<String, String> bad = new TreeMap<>();
            owner.forEach((noise, madeFor) -> {
                List<String> reached = targets.getOrDefault(noise, List.of()).stream()
                        .map(n -> n.getCdNucleus() + " " + n.getIndex()).toList();
                if (reached.size() != 1 || !reached.get(0).equals(madeFor)) {
                    bad.put(madeFor + " (" + noise.getCd() + ")", reached.toString());
                }
            });
            return bad;
        }
    }

    /**
     * The model built as the engine builds it, up to the synapses, with seed 1, with both noises of
     * the motoneurons turned on or as the scenario has them. Each generator is paired with the neuron
     * it was made for by the order in which {@code NeuralTractFactory} makes them: nucleus by nucleus, each active
     * type of the nucleus in the order of the configuration, unit by unit; for a motoneuron one
     * generator of each of its noises that is on, for a Renshaw cell one of each of its noises that
     * is on and then its spontaneous firing.
     */
    private static Wiring wiring(String id, boolean bothOn) throws Exception {
        return wiring(id, bothOn, false);
    }

    /**
     * As above, and with {@code renshawNoises} the two noises of the Renshaw cells added, as the
     * editor stores them (category {@code Noise}, nucleus {@code DT}, Poisson); the synapses of both
     * are in the table of every scenario.
     */
    private static Wiring wiring(String id, boolean bothOn, boolean renshawNoises) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setTFin(scenario.durationMs());
        conf.setStep(scenario.stepMs());
        conf.setStoreResults(false);
        conf.setStoreSignals(true);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        if (renshawNoises) {
            for (String type : List.of(ReMoto.NoiseExcitatoryRC, ReMoto.NoiseInhibitoryRC)) {
                NeuronVO noise = new NeuronVO();
                noise.setCategory(ReMoto.Noise);
                noise.setType(type);
                noise.setCdNucleus(ReMoto.DT);
                noise.setActive(true);
                noise.setQuantity(1);
                noise.setDistribution("P");
                noise.setMean(20);
                conf.getNeuronTypes().add(noise);
            }
        }
        List<NeuronVO> on = new ArrayList<>();
        for (Object o : conf.getNeuronTypes(ReMoto.DT, ReMoto.Noise)) {
            NeuronVO noise = (NeuronVO) o;
            if (bothOn && (ReMoto.NoiseExcitatoryMN.equals(noise.getType()) || ReMoto.NoiseInhibitoryMN.equals(noise.getType()))) {
                noise.setActive(true);
            }
            if (noise.isActive()) {
                on.add(noise);
            }
        }
        Simulation sim = new Simulation(conf, "noise");
        Rng.seed(1);
        try {
            sim.createNetwork();
            sim.createJoint();
            sim.resetMuscles(scenario.stepMs());
            sim.createInputs();
            sim.createStimulation();
            sim.createSynapses();
        } finally {
            Rng.reset();
        }

        List<SpinalNeuron> receivers = new ArrayList<>();
        Map<SynapseGroup, SpinalNeuron> groupOwner = new IdentityHashMap<>();
        List<Neuron> noises = new ArrayList<>();
        for (Neuron[] pool : sim.getNeurons()) {
            for (int j = 0; pool != null && j < pool.length; j++) {
                Neuron n = pool[j];
                if (n instanceof Motoneuron || (n instanceof Interneuron && ReMoto.RC.equals(n.getType()))) {
                    SpinalNeuron s = (SpinalNeuron) n;
                    receivers.add(s);
                    for (SynapseGroup g : List.of(s.getDendExcitSynapses(), s.getDendInhibSynapses(),
                            s.getSomaExcitSynapses(), s.getSomaInhibSynapses())) {
                        if (g != null) {
                            groupOwner.put(g, s);
                        }
                    }
                } else if (n != null && ReMoto.Noise.equals(n.getCategory())) {
                    noises.add(n);
                }
            }
        }

        Map<Neuron, List<SpinalNeuron>> targets = new IdentityHashMap<>();
        for (Neuron noise : noises) {
            List<SpinalNeuron> reached = new ArrayList<>();
            for (Object g : noise.getTransmittingSynapses()) {
                SpinalNeuron s = groupOwner.get(g);
                if (s != null) {
                    reached.add(s);
                }
            }
            if (!reached.isEmpty()) {
                targets.put(noise, reached);
            }
        }

        // The neuron each generator was made for, in the order of NeuralTractFactory
        List<String> madeFor = new ArrayList<>();
        boolean spontaneous = conf.getMiscellaneous(ReMoto.spontaneousRC_mean) >= 0;
        for (Object nucleus : conf.getNuclei()) {
            String cd = ((Nucleus) nucleus).getCd();
            NeuronVO s = conf.getCompleteNeuronType(cd, ReMoto.S);
            NeuronVO fr = conf.getCompleteNeuronType(cd, ReMoto.FR);
            for (Object t : conf.getNeuronTypes()) {
                NeuronVO type = (NeuronVO) t;
                if (!type.isActive() || type.getQuantity() == 0 || !type.getCdNucleus().equals(cd)) {
                    continue;
                }
                for (int index = 0; index < type.getQuantity(); index++) {
                    if (ReMoto.MN.equals(type.getCategory())) {
                        int indexCategory = index + 1;
                        if (ReMoto.FR.equals(type.getType())) {
                            indexCategory += s.getQuantity();
                        } else if (ReMoto.FF.equals(type.getType())) {
                            indexCategory += s.getQuantity() + fr.getQuantity();
                        }
                        for (NeuronVO noise : on) {
                            if (ReMoto.NoiseExcitatoryMN.equals(noise.getType()) || ReMoto.NoiseInhibitoryMN.equals(noise.getType())) {
                                madeFor.add(cd + " " + indexCategory);
                            }
                        }
                    } else if (ReMoto.RC.equals(type.getType())) {
                        for (NeuronVO noise : on) {
                            if (ReMoto.NoiseExcitatoryRC.equals(noise.getType()) || ReMoto.NoiseInhibitoryRC.equals(noise.getType())) {
                                madeFor.add(cd + " " + (index + 1));
                            }
                        }
                        if (spontaneous) {
                            madeFor.add(cd + " " + (index + 1));
                        }
                    }
                }
            }
        }
        assertThat(noises).as("the generators, in the order they were made").hasSize(madeFor.size());
        Map<Neuron, String> owner = new IdentityHashMap<>();
        for (int i = 0; i < noises.size(); i++) {
            owner.put(noises.get(i), madeFor.get(i));
        }
        return new Wiring(receivers, targets, owner);
    }
}
