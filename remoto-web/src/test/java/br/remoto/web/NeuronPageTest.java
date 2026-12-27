package br.remoto.web;

import br.remoto.core.simulation.util.ElectroCalculation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page of the guide for people who use NEURON (guide/neuron/, issue #233): the keys and the values of its table
 * are those of the scenario it names, in the two languages. The input resistances of its second table come from NEURON
 * 9.0.2, run by hand on 2026-12-27 with the script of the page; here the values with one segment are compared with the
 * formulas of the engine.
 */
class NeuronPageTest {

    private static final Path DOCS = Path.of("..", "docs");
    private static final String SCENARIO = "maximal-contraction-triceps";

    @ParameterizedTest
    @CsvSource({"guide/neuron, .", "guide/pt/neuron, ','"})
    void theTableHasTheKeysAndTheValuesOfTheScenario(String page, String point) throws IOException {
        String table = table(page, 0);
        JsonNode s = scenario();
        Map<String, String> soleus = Map.of("CD_NUCLEUS", "SOL", "CD_NEURON_TYPE", "S");
        row(table, "<code>L_SOMA1</code>, <code>D_SOMA1</code>", point,
                value(s, "NEURON_TYPE", soleus, "L_SOMA1"), value(s, "NEURON_TYPE", soleus, "D_SOMA1"), "&micro;m");
        row(table, "<code>L_DEND1</code>, <code>D_DEND1</code>", point,
                value(s, "NEURON_TYPE", soleus, "L_DEND1"), value(s, "NEURON_TYPE", soleus, "D_DEND1"), "&micro;m");
        row(table, "<code>RI</code>, <code>CM</code>", point,
                value(s, "NEURON_TYPE", soleus, "RI"), "Ω&middot;cm", value(s, "NEURON_TYPE", soleus, "CM"), "&micro;F/cm²");
        row(table, "<code>RM_SOMA1</code>, <code>RM_DEND1</code>", point,
                value(s, "NEURON_TYPE", soleus, "RM_SOMA1"), value(s, "NEURON_TYPE", soleus, "RM_DEND1"), "Ω&middot;cm²");
        String[] channels = {"gNaM-S", "gKN-S", "gKQ-S", "gCaP-S"};
        String[] gmax = new String[channels.length + 1];
        for (int i = 0; i < channels.length; i++) {
            assertThat(table).contains("<code>" + channels[i] + "</code>");
            gmax[i] = value(s, "MARKOV_TYPE", Map.of("CD_NUCLEUS", "SOL", "CD_MARKOV_TYPE", channels[i]), "GMAX");
        }
        gmax[channels.length] = "mS/cm²";
        row(table, "<code>gCaP-S</code>", point, gmax);
        Map<String, String> ia = Map.of("CD_NUCLEUS", "SOL", "CD_NUCLEUS_PRE", "SOL", "CD_CONDUCTANCE_TYPE", "AF Ia-MN S");
        row(table, "<code>DELAY</code>", point, value(s, "CONDUCTANCE_TYPE", ia, "GMAX"), "nS",
                value(s, "CONDUCTANCE_TYPE", ia, "DELAY"), "ms", value(s, "CONDUCTANCE_TYPE", ia, "E"), "mV",
                value(s, "CONDUCTANCE_TYPE", ia, "COMPARTMENT"));
        row(table, "<code>CONNECTIVITY</code>", point, value(s, "CONDUCTANCE_TYPE", ia, "CONNECTIVITY"), "%");
        row(table, "<code>IMAX</code>", point,
                value(s, "INJECTED_CURRENT", Map.of("CD_NUCLEUS", "SOL", "CD_NEURON_TYPE", "S"), "IMAX"), "nA");
        row(table, "<code>stepMs</code>, <code>durationMs</code>", point, number(s.get("stepMs")), number(s.get("durationMs")), "ms");
        // one value of each potential for the sodium, the two potassium channels and the calcium
        String e = value(s, "MARKOV_TYPE", Map.of("CD_NUCLEUS", "SOL", "CD_MARKOV_TYPE", "gKN-S"), "E");
        assertThat(value(s, "MARKOV_TYPE", Map.of("CD_NUCLEUS", "SOL", "CD_MARKOV_TYPE", "gKQ-S"), "E")).isEqualTo(e);
        row(table, "<code>ena</code>, <code>ek</code>, <code>eca</code>", point,
                value(s, "MARKOV_TYPE", Map.of("CD_NUCLEUS", "SOL", "CD_MARKOV_TYPE", "gNaM-S"), "E"), e.replace("-", "&minus;"),
                value(s, "MARKOV_TYPE", Map.of("CD_NUCLEUS", "SOL", "CD_MARKOV_TYPE", "gCaP-S"), "E"), "mV");
    }

    @Test
    void withOneSegmentTheInputResistancesAreThoseOfTheFormulasOfTheEngine() throws IOException {
        JsonNode s = scenario();
        String first = resistance(s, "S", "1");
        String last = resistance(s, "FF", "2");
        assertThat(table("guide/neuron", 1)).contains("<td>" + first + " MΩ</td>", "<td>" + last + " MΩ</td>");
        assertThat(table("guide/pt/neuron", 1)).contains("<td>" + first.replace('.', ',') + " MΩ</td>",
                "<td>" + last.replace('.', ',') + " MΩ</td>");
    }

    private static String resistance(JsonNode s, String type, String end) {
        Map<String, String> key = Map.of("CD_NUCLEUS", "SOL", "CD_NEURON_TYPE", type);
        double[] v = new double[7];
        String[] columns = {"L_SOMA" + end, "D_SOMA" + end, "L_DEND" + end, "D_DEND" + end, "RM_SOMA" + end, "RM_DEND" + end, "RI"};
        for (int i = 0; i < v.length; i++) {
            v[i] = Double.parseDouble(value(s, "NEURON_TYPE", key, columns[i])) / (i < 4 ? 1e4 : 1);
        }
        ElectroCalculation electro = new ElectroCalculation();
        double soma = electro.calcGLeak(Math.PI * v[0] * v[1], v[4]);
        double dendrite = electro.calcGLeak(Math.PI * v[2] * v[3], v[5]);
        return String.format(Locale.ROOT, "%.2f", electro.calcRn(electro.calcGCoupling(v[6], v[2], v[3], v[0], v[1]), soma, dendrite));
    }

    /** The row of a key has the values, in this order, in its third cell. */
    private static void row(String table, String key, String point, String... values) {
        String found = null;
        for (String row : table.split("<tr>")) {
            if (row.contains(key)) {
                assertThat(found).as("one row with %s", key).isNull();
                found = row;
            }
        }
        assertThat(found).as("the row of %s", key).isNotNull();
        Matcher cells = Pattern.compile("(?s)<td>(.*?)</td>").matcher(found);
        assertThat(cells.find() && cells.find()).isTrue();
        StringBuilder order = new StringBuilder("(?s)");
        for (String value : values) {
            // a number is not a part of another one; a unit may touch its number, as in 80%
            order.append(".*?").append(value.matches("[0-9.]+")
                    ? "(?<![0-9.,])" + Pattern.quote(value.replace(".", point)) + "(?![0-9])" : Pattern.quote(value));
        }
        assertThat(cells.group(1)).as("the values of %s", key).containsPattern(order.toString());
    }

    private static String value(JsonNode s, String name, Map<String, String> key, String column) {
        JsonNode table = s.at("/legacy/tables/" + name);
        Map<String, Integer> at = new HashMap<>();
        for (JsonNode c : table.get("columns")) {
            at.put(c.asString(), at.size());
        }
        String found = null;
        for (JsonNode row : table.get("rows")) {
            if (key.entrySet().stream().allMatch(k -> k.getValue().equals(row.get(at.get(k.getKey())).asString()))) {
                assertThat(found).as("one row of %s with %s", name, key).isNull();
                found = number(row.get(at.get(column)));
            }
        }
        assertThat(found).as("%s of %s in %s", column, key, name).isNotNull();
        return found;
    }

    private static String number(JsonNode value) {
        return value.isNumber() ? new BigDecimal(value.asString()).stripTrailingZeros().toPlainString() : value.asString();
    }

    private static String table(String page, int index) throws IOException {
        Matcher tables = Pattern.compile("(?s)<table>.*?</table>")
                .matcher(Files.readString(DOCS.resolve(page).resolve("index.html")).replace("\r\n", "\n"));
        for (int i = 0; i <= index; i++) {
            assertThat(tables.find()).isTrue();
        }
        return tables.group();
    }

    private static JsonNode scenario() throws IOException {
        return JsonMapper.shared().readTree(Path.of("..", "scenarios", SCENARIO + ".json").toFile());
    }
}
