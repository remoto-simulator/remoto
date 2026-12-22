package br.remoto.core.engine.legacy;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.DynamicVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code Configuration.getDynamicType} answers "no dynamics" for a synapse that has no row of
 * synaptic dynamics. Until 30/11/2026 it wrote that answer into the <b>last</b> row of the list
 * (the fallback added in March 2014 reused the loop variable), so the row of another synapse took
 * the key of the one asked for and the type "N".
 *
 * <p>Measured before the fix on the public scenarios there were then, 45, by counting the dynamics
 * every synapse received while the network was built: the table was rewritten in 34 of them, always
 * in its last row, TA Ia->MN; no synapse received a type other than its row's, because that row is
 * "N" in the six scenarios where it has synapses and has none in the others. The engine output did
 * not change (the golden masters of those scenarios and of the 30 configurations of the original
 * database pass unchanged). The editor did save the rewrite: a depressing row became "N"
 * ({@code EditorSaveTruthTest} in remoto-web). The rewrite was harmless in these scenarios only by
 * the order of the rows; a scenario whose last row is depressing and has synapses would have lost
 * the depression of the synapses built after the first lookup that missed.
 */
class DynamicTypeLookupTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    static Stream<Path> publicScenarios() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /**
     * A failure means a lookup that misses changes the table again: the row of another synapse
     * loses its key or its type.
     */
    @Test
    void aSynapseWithoutARowGetsNoDynamicsAndTheTableIsUntouched() throws IOException {
        Configuration conf = load(SCENARIOS.resolve("remoto-17-default-soleus-contraction.json"));
        List<String> before = rows(conf);
        assertThat(before).as("the soleus scenario has rows of synaptic dynamics").isNotEmpty();

        DynamicVO answer = conf.getDynamicType("no such synapse", "no such pool", "no such pool");

        assertThat(answer.getDynamicType()).as("a synapse without a row has no dynamics")
                .isEqualTo(ReMoto.noDynamics);
        assertThat(answer.getCdConductanceType()).as("the answer carries the key that was asked for")
                .isEqualTo("no such synapse");
        assertThat(rows(conf)).as("asking must not rewrite any row, in particular the last one")
                .isEqualTo(before);
        assertThat(conf.getDynamicTypes()).as("nor add one").doesNotContain(answer);
    }

    /**
     * A failure names a public scenario whose table of synaptic dynamics is rewritten while the
     * engine builds the network: some synapse type has no row, and the lookup changed another row.
     */
    @ParameterizedTest
    @MethodSource("publicScenarios")
    void buildingTheNetworkLeavesTheDynamicsTableAsItWas(Path file) throws IOException {
        Scenario scenario = MAPPER.readValue(Files.readAllBytes(file), Scenario.class);
        Configuration conf = load(file);
        List<String> before = rows(conf);

        new LegacyEngine(1).run(conf, scenario.seed(), Math.min(1, scenario.durationMs()), scenario.stepMs(),
                silent());

        assertThat(rows(conf)).as("rows of SYNAPTIC_DYNAMICS after building the network of %s",
                file.getFileName()).isEqualTo(before);
    }

    private static Configuration load(Path file) throws IOException {
        Scenario scenario = MAPPER.readValue(Files.readAllBytes(file), Scenario.class);
        return LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
    }

    private static List<String> rows(Configuration conf) {
        List<String> out = new ArrayList<>();
        for (Object o : conf.getDynamicTypes()) {
            DynamicVO v = (DynamicVO) o;
            out.add(v.getCdNucleusPre() + " " + v.getCdNucleus() + " " + v.getCdConductanceType() + " = "
                    + v.getDynamicType() + " tau " + v.getTau() + " variation " + v.getVariation());
        }
        return out;
    }

    private static RunContext silent() {
        ResultSink sink = new ResultSink() {
            @Override
            public void series(String name, String unit, double[] timeMs, double[] values) {
            }

            @Override
            public void spikes(String name, int[] units, double[] timeMs) {
            }
        };
        return new RunContext() {
            @Override
            public void progress(double fraction) {
            }

            @Override
            public boolean isCancelled() {
                return false;
            }

            @Override
            public ResultSink results() {
                return sink;
            }
        };
    }
}
