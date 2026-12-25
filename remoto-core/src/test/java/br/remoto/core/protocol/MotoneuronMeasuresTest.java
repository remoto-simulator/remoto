package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * The side of ReMoto in the comparison with NEURON (issue #218): the measures of the motoneurons of
 * {@code python/neuron/cells.json} at four steps of integration.
 *
 * <p>It asserts nothing: it writes the file named by {@code -Dremoto.neuron.measures=FILE}, and is skipped
 * without it.
 */
@EnabledIfSystemProperty(named = "remoto.neuron.measures", matches = ".+")
class MotoneuronMeasuresTest {

    static final double[] STEPS = {0.05, 0.025, 0.0125, 0.00625};

    @Test
    void measure() throws Exception {
        ObjectMapper json = new ObjectMapper();
        Path folder = Path.of("..", "python", "neuron");
        JsonNode protocol = json.readTree(Files.readAllBytes(folder.resolve("protocol.json")));
        List<Object> out = new ArrayList<>();
        for (JsonNode cell : json.readTree(Files.readAllBytes(folder.resolve("cells.json"))).get("cells")) {
            JsonNode input = protocol.get("inputs").get(cell.get("unit").asString() + "-" + cell.get("calcium").asString());
            // one thread per step; each cell is its own, so the numbers do not depend on it
            Map<String, Object> steps = new ConcurrentSkipListMap<>(
                    Comparator.comparing((String s) -> Double.valueOf(s)).reversed());
            Arrays.stream(STEPS).parallel().forEach(step -> steps.put(Double.toString(step),
                    new PulseCell(cell, protocol, step)
                            .measures(input.get("currents"), input.get("synapticGmax").asDouble())));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("unit", cell.get("unit").asInt());
            row.put("calcium", cell.get("calcium").asString());
            row.put("steps", steps);
            out.add(row);
        }
        Files.write(Path.of(System.getProperty("remoto.neuron.measures")), json.writeValueAsBytes(out));
    }
}
