package br.remoto.core.model.neuron;

import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The continuous membrane at the default step against the spikes of the same motoneurons in NEURON, written in
 * {@code continuous-neuron.json} (issue #223, section 43.2 of the model notes). {@link ContinuousMembraneStepTest} compares the
 * membrane with itself at a finer step, so an error in an equation would pass there; here it does not.
 */
class ContinuousMembraneAgainstNeuronTest {

    private static final double STEP = 0.05;
    private static final double DURATION_MS = 1000;
    /** The largest difference found was 0.019 ms with a current and 0.009 ms with synaptic input. */
    private static final double WITHIN_MS_CURRENT = 0.03, WITHIN_MS_SYNAPTIC = 0.015;

    private static final JsonNode REFERENCE = reference();

    static IntStream cases() {
        return IntStream.range(0, REFERENCE.get("cases").size());
    }

    @ParameterizedTest
    @MethodSource("cases")
    void theSpikesAreThoseOfNeuron(int index) throws IOException {
        JsonNode reference = REFERENCE.get("cases").get(index);
        String name = "unit %d, gammaCa %s, %s %s".formatted(reference.get("unit").asInt(), reference.get("gammaCa"),
                reference.get("input").asString(), reference.get("value"));
        List<Double> found = spikes(reference);
        JsonNode expected = reference.get("spikes");
        assertThat(found).as("the number of spikes of %s", name).hasSize(expected.size());
        double largest = 0;
        for (int i = 0; i < expected.size(); i++) {
            largest = Math.max(largest, Math.abs(found.get(i) - expected.get(i).asDouble()));
        }
        assertThat(largest).as("the largest difference of a spike of %s (ms)", name)
                .isLessThan(synaptic(reference) ? WITHIN_MS_SYNAPTIC : WITHIN_MS_CURRENT);
    }

    @Test
    void theReferenceHasSpikesOfTheThreeUnitsAndBothInputs() {
        assertThat(REFERENCE.get("cases")).hasSize(6).allSatisfy(c -> assertThat(c.get("spikes").size()).isGreaterThan(10));
    }

    private static boolean synaptic(JsonNode reference) {
        return reference.get("input").asString().equals("synaptic");
    }

    private static List<Double> spikes(JsonNode reference) throws IOException {
        double gammaCa = reference.get("gammaCa").asDouble(), value = reference.get("value").asDouble();
        JsonNode unit = REFERENCE.get("units").get(reference.get("unit").asString());
        ContinuousMotoneuronMembrane mn = new ContinuousMotoneuronMembrane(new MembraneSettings() {
            public double step() { return STEP; }
            public double stepByTwo() { return STEP / 2; }
            public double stepBySix() { return STEP / 6; }
            public double gammaCa() { return gammaCa; }
            public double motoneuronSomaRefractoryPeriod() { return 5; }
        });
        mn.setCapacitanceSoma(unit.get("capacitanceSoma").asDouble());
        mn.setCapacitanceDend(unit.get("capacitanceDend").asDouble());
        mn.setGLeakSoma(unit.get("gLeakSoma").asDouble());
        mn.setGLeakDend(unit.get("gLeakDend").asDouble());
        mn.setGCoupling(unit.get("gCoupling").asDouble());
        mn.setGNaBar(unit.get("gNaBar").asDouble());
        mn.setGNapBar(unit.get("gNapBar").asDouble());
        mn.setGKfBar(unit.get("gKfBar").asDouble());
        mn.setGKsBar(unit.get("gKsBar").asDouble());
        mn.setGCaLBar(unit.get("gCaLBar").asDouble());
        mn.reset();
        if (synaptic(reference)) {
            SynapseGroup excitation = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false);
            mn.setDendExcit(excitation);
            JsonNode trains = new ObjectMapper().readTree(Path.of("..", "python", "neuron", "protocol.json").toFile())
                    .get("synapticInstants");
            for (int axon = 0; axon < trains.size(); axon++) {
                Synapse synapse = excitation.add("axon" + axon, value, 0, SynapticDynamics.NONE);
                trains.get(axon).forEach(t -> excitation.receiveSpike(t.asDouble(), synapse));
            }
        } else {
            mn.setInjection(t -> value, null);
        }
        List<Double> spikes = new ArrayList<>();
        for (int i = 0; i < Math.round(DURATION_MS / STEP); i++) {
            mn.stepDendrite(i * STEP);
            if (mn.stepSoma(i * STEP)) {
                mn.fireSoma(mn.somaSpikeTime());
                spikes.add(mn.somaSpikeTime());
            }
        }
        return spikes;
    }

    private static JsonNode reference() {
        try (InputStream in = ContinuousMembraneAgainstNeuronTest.class.getResourceAsStream("continuous-neuron.json")) {
            return new ObjectMapper().readTree(in);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
