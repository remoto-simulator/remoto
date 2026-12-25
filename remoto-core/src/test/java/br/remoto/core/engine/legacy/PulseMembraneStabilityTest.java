package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * No motoneuron of a public scenario with the pulse membrane alternates at the default step (issue #219).
 *
 * <p>After an action potential the slow and the fast potassium together make the soma fast. Until engine
 * {@code evt1} the step of 0.05 ms was then past the stability limit of the Runge-Kutta in part of the FR units of
 * the ankle profile, and the potential went up and down from one step to the next. Here each motoneuron, built by
 * the factory of the engine, fires alone under a strong current in the soma, so that the potassium of several
 * spikes adds up. The potential turns only a few times in each spike: a turn at every one of
 * {@value #TURNS} steps in a row is the numerical method and not the membrane.
 */
class PulseMembraneStabilityTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final double STEP = 0.05;
    private static final double CURRENT_NA = 60;
    private static final double CURRENT_MS = 30;
    private static final double DURATION_MS = 35;
    private static final double PROBE_MS = 1;
    private static final int TURNS = 4;
    /** The smallest change between two steps that counts as a turn, far above the rounding. */
    private static final double TURN_MV = 1e-3;

    @Test
    void noMotoneuronOfAPublicScenarioAlternatesAtTheDefaultStep() throws Exception {
        List<Path> files;
        try (Stream<Path> all = Files.list(SCENARIOS)) {
            files = all.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        List<String> alternating = new ArrayList<>();
        Map<List<Double>, Boolean> known = new HashMap<>();
        int scenarios = 0;
        for (Path file : files) {
            Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(file), Scenario.class);
            if (scenario.legacy() == null) {
                continue;
            }
            int units = 0;
            int turning = 0;
            for (Motoneuron mn : motoneurons(scenario)) {
                if (mn.membrane() instanceof MotoneuronMembrane membrane) {
                    units++;
                    List<Double> same = identity(membrane);
                    Boolean alternates = known.get(same);
                    if (alternates == null) {
                        alternates = alternates(membrane, file.getFileName() + ", " + mn.getCdNucleus() + " " + mn.getIndex());
                        known.put(same, alternates);
                    }
                    if (alternates) {
                        turning++;
                    }
                }
            }
            if (units > 0) {
                scenarios++;
            }
            if (turning > 0) {
                alternating.add(file.getFileName() + ": " + turning + " of " + units);
            }
        }
        assertThat(scenarios).as("public scenarios with the pulse membrane").isGreaterThan(70);
        assertThat(alternating).as("scenarios with motoneurons that alternate from step to step").isEmpty();
    }

    /**
     * What tells one motoneuron from another here, so that each is run once although many scenarios have it: the
     * passive values and the potentials after a forced spike, which depend on all its channels. The threshold is left
     * out, since it only chooses the instants of the spikes.
     */
    private static List<Double> identity(MotoneuronMembrane m) {
        m.reset();
        m.setInjection(null, null);
        m.fireSoma(0);
        m.startPersistentInwardCurrent(0);
        for (int i = 0; i * STEP <= PROBE_MS; i++) {
            m.stepDendrite(i * STEP);
            m.stepSoma(i * STEP);
        }
        return List.of(m.capacitanceSoma(), m.capacitanceDend(), m.gLeakSoma(), m.gLeakDend(), m.gCoupling(), m.vs(), m.vd());
    }

    private static boolean alternates(MotoneuronMembrane m, String what) {
        m.reset();
        m.setInjection(t -> t <= CURRENT_MS ? CURRENT_NA : 0, null);
        int spikes = 0;
        int turns = 0;
        int longest = 0;
        double v = m.vs();
        double change = 0;
        for (int i = 0; i * STEP <= DURATION_MS; i++) {
            double t = i * STEP;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                m.fireSoma(m.somaSpikeTime());
                spikes++;
            }
            m.checkPersistentInwardCurrent(t);
            double now = m.vs() - v;
            v = m.vs();
            turns = now * change < 0 && Math.min(Math.abs(now), Math.abs(change)) > TURN_MV ? turns + 1 : 0;
            longest = Math.max(longest, turns);
            change = now;
        }
        assertThat(spikes).as("spikes of %s: without them the test sees nothing", what).isGreaterThan(1);
        return longest >= TURNS;
    }

    private static List<Motoneuron> motoneurons(Scenario scenario) {
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setStep(STEP);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(scenario.seed());
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        List<Motoneuron> found = new ArrayList<>();
        for (Neuron[] nucleus : neurons) {
            for (Neuron neuron : nucleus == null ? new Neuron[0] : nucleus) {
                if (neuron instanceof Motoneuron mn) {
                    found.add(mn);
                }
            }
        }
        return found;
    }
}
