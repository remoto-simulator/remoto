package br.remoto.core.protocol;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The pulse motoneuron of ReMoto against the same equations in the NEURON simulator (issue #218), by the output
 * of NEURON kept in {@code python/neuron/neuron.json}: NEURON does not have to be installed. It guards the
 * equations, the units and the order of the operations of {@code MotoneuronMembrane}, which a comparison of
 * ReMoto with itself does not see. {@code python/neuron/README.md} has the whole comparison.
 */
class MotoneuronAgainstNeuronTest {

    /** The step of the scenarios. Until issue #219 the spikes were up to 9 ms away with it, in 1 s. */
    private static final double STEP = 0.05;
    /** The largest difference is of 0.08 ms with the constant currents. */
    private static final double SPIKE_MS = 0.1;

    @TestFactory
    List<DynamicTest> theSameMotoneuronInTheTwoSimulators() throws Exception {
        ObjectMapper json = new ObjectMapper();
        Path folder = Path.of("..", "python", "neuron");
        JsonNode protocol = json.readTree(Files.readAllBytes(folder.resolve("protocol.json")));
        JsonNode cells = json.readTree(Files.readAllBytes(folder.resolve("cells.json"))).get("cells");
        JsonNode neuron = json.readTree(Files.readAllBytes(folder.resolve("neuron.json"))).get("cells");
        assertThat(neuron.size()).isEqualTo(cells.size()).isPositive();
        List<DynamicTest> tests = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            JsonNode cell = cells.get(i);
            JsonNode expected = neuron.get(i).get("measures");
            String name = cell.get("unit").asString() + "-" + cell.get("calcium").asString();
            assertThat(neuron.get(i).get("unit").asString() + "-" + neuron.get(i).get("calcium").asString())
                    .isEqualTo(name);
            tests.add(DynamicTest.dynamicTest(name,
                    () -> compare(cell, protocol, protocol.get("inputs").get(name), expected)));
        }
        return tests;
    }

    private static void compare(JsonNode values, JsonNode protocol, JsonNode input, JsonNode expected) {
        PulseCell cell = new PulseCell(values, protocol, STEP);
        double probe = protocol.get("probe").asDouble();
        double[] v = cell.run(probe, Double.POSITIVE_INFINITY, protocol.get("probeMs").asDouble(), 0).vs();
        double resistance = expected.get("inputResistance").asDouble();
        assertThat(v[v.length - 1] / probe).as("input resistance, MOhm")
                .isCloseTo(resistance, within(resistance * 1e-3));

        Map<String, Object> ahp = new HashMap<>();
        cell.ahp(ahp);
        for (String q : List.of("ahpAmplitude", "ahpDuration")) {
            double there = expected.get(q).asDouble();
            assertThat((double) ahp.get(q)).as(q).isCloseTo(there, within(there * 1e-3));
        }

        double duration = protocol.get("trainMs").asDouble();
        JsonNode currents = input.get("currents");
        for (int k = 0; k < currents.size(); k++) {
            double current = currents.get(k).asDouble();
            List<Double> spikes = cell.run(current, Double.POSITIVE_INFINITY, duration, 0).spikes();
            near(spikes, expected.get("trains").get(k), current + " nA");
        }
        List<Double> spikes = cell.run(0, 0, duration, input.get("synapticGmax").asDouble()).spikes();
        near(spikes, expected.get("synaptic"), "synaptic input");
    }

    private static void near(List<Double> spikes, JsonNode expected, String what) {
        assertThat(spikes).as("spikes, %s", what).hasSize(expected.size()).isNotEmpty();
        for (int i = 0; i < spikes.size(); i++) {
            assertThat(spikes.get(i)).as("spike %d, %s", i + 1, what)
                    .isCloseTo(expected.get(i).asDouble(), within(SPIKE_MS));
        }
    }
}
