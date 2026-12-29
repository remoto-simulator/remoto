package br.remoto.core.engine.legacy;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.util.SpillScope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A run that does not save some of its outputs gives, in the others, the bits of the complete run (issue
 * #255).
 *
 * <p>The choice of what a run saves is a choice of files: the engine does the same operations and the
 * same draws, and only does not write. If one of these comparisons fails, leaving an output out has
 * changed the simulation, and two runs of the same scenario, seed and engine version are no longer the
 * same run.
 */
class LeftOutOutputsTest {

    /** The window of {@link PublicScenariosTest}, for the same reason: the cost in the CI. */
    private static final double SHORT_RUN_MS = 40;

    /** More than one block of the stored series (4096 steps), so that blocks go to the file of the run. */
    private static final double LONGER_RUN_MS = 500;

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final Path OUTPUT_NAMES = Path.of("..", "python", "src", "pyremoto", "output_names.json");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static Stream<Path> publicScenarios() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /**
     * Each public scenario in a run that saves one group and leaves out the others, the groups in turn from one
     * scenario to the next: with all three, each scenario would run four times, 13 minutes on a laptop.
     * {@code -Dremoto.leftout.all=true} runs the three, for a change in what is saved; the 90 scenarios passed
     * so when the choice was written (2026-12-29).
     */
    @ParameterizedTest
    @MethodSource("publicScenarios")
    void whatIsSavedHasTheBitsOfTheCompleteRun(Path file) throws Exception {
        Scenario scenario = mapper.readValue(Files.readString(file), Scenario.class).withDuration(SHORT_RUN_MS);
        Recorder complete = run(scenario, Set.of());
        OutputGroup[] groups = OutputGroup.values();
        int turn = publicScenarios().toList().indexOf(file) % groups.length;
        for (OutputGroup saved : Boolean.getBoolean("remoto.leftout.all") ? groups : new OutputGroup[] {groups[turn]}) {
            compare(complete, scenario, EnumSet.complementOf(EnumSet.of(saved)));
        }
    }

    /** Longer than a block of the stored series, with every group alone and with none. */
    @ParameterizedTest
    @EnumSource(OutputGroup.class)
    void theSameInARunLongerThanABlock(OutputGroup group) throws Exception {
        Scenario scenario = scenario("legacy-soleus-contraction").withDuration(LONGER_RUN_MS);
        Recorder complete = run(scenario, Set.of());
        assertThat(complete.outputs.keySet().stream().map(OutputGroup::of))
                .as("the scenario has outputs of the group, or the comparison says nothing").contains(group);
        compare(complete, scenario, EnumSet.of(group));
        compare(complete, scenario, EnumSet.allOf(OutputGroup.class));
    }

    /**
     * The disk is what the choice saves: with only the spikes, no block of the stored series goes to the
     * temporary file of the run, which otherwise grows with the simulated time.
     */
    @Test
    void whatIsLeftOutTakesNoRoomInTheTemporaryFile() throws Exception {
        Scenario scenario = scenario("legacy-soleus-contraction").withDuration(LONGER_RUN_MS);
        long complete = spilledBytes(scenario, Set.of());
        long withoutMembrane = spilledBytes(scenario, EnumSet.of(OutputGroup.MEMBRANE));
        long withoutForce = spilledBytes(scenario, EnumSet.of(OutputGroup.FORCE));

        assertThat(complete).isPositive();
        assertThat(withoutMembrane).isPositive().isLessThan(complete);
        assertThat(withoutForce).isPositive().isLessThan(complete);
        assertThat(spilledBytes(scenario, EnumSet.of(OutputGroup.EMG)))
                .as("the EMG is computed after the run: it stores nothing during it").isEqualTo(complete);
        assertThat(spilledBytes(scenario, EnumSet.of(OutputGroup.FORCE, OutputGroup.MEMBRANE))).isZero();
    }

    /**
     * pyremoto tells the outputs of each group by its table of names, and the engine by
     * {@link OutputGroup#of}: apart, a script would be told that a run did not save an output which its
     * scenario does not have, or the contrary.
     */
    @Test
    void theGroupsOfTheTableOfPyremotoAreThoseOfTheEngine() throws Exception {
        List<String> files = new ArrayList<>();
        for (JsonNode row : mapper.readTree(Files.readString(OUTPUT_NAMES)).get("outputs")) {
            String file = row.get("file").asString();
            OutputGroup group = OutputGroup.of(file.replaceFirst("<.*", ""));
            assertThat(row.has("group") ? row.get("group").asString() : null).as("the group of %s", file)
                    .isEqualTo(group == null ? null : group.key());
            files.add(file);
        }
        assertThat(files).as("the outputs of output_names.json").hasSizeGreaterThan(40);
    }

    @Test
    void anUnknownGroupIsAnErrorThatNamesTheKnownOnes() {
        assertThat(OutputGroup.parse(List.of("emg", " force "))).containsExactlyInAnyOrder(OutputGroup.EMG, OutputGroup.FORCE);
        assertThat(OutputGroup.keys(EnumSet.allOf(OutputGroup.class))).containsExactly("force", "emg", "membrane");
        assertThatThrownBy(() -> OutputGroup.parse(List.of("emgs")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("force, emg, membrane");
        assertThatThrownBy(() -> OutputGroup.parse(List.of("spikes")))
                .as("the spikes cannot be left out").hasMessageContaining("always saved");
    }

    private static void compare(Recorder complete, Scenario scenario, Set<OutputGroup> leftOut) {
        Recorder partial = run(scenario, leftOut);
        Map<String, String> expected = new TreeMap<>(complete.outputs);
        expected.keySet().removeIf(name -> {
            OutputGroup group = OutputGroup.of(name);
            return group != null && leftOut.contains(group);
        });
        assertThat(partial.outputs.keySet()).as("%s without %s: what is saved", scenario.id(), leftOut)
                .isEqualTo(expected.keySet());
        for (String name : expected.keySet()) {
            String whole = LegacyResults.CATALOG.equals(name)
                    ? withoutLeftOut(expected.get(name), complete.outputs.keySet(), expected.keySet()) : expected.get(name);
            assertThat(partial.outputs.get(name)).as("%s without %s: %s", scenario.id(), leftOut, name).isEqualTo(whole);
        }
    }

    /** The catalogue of the complete run without the lines of the outputs that were not saved. */
    private static String withoutLeftOut(String catalog, Set<String> all, Set<String> saved) {
        return Arrays.stream(catalog.split("\n"))
                .filter(line -> {
                    String name = line.substring(0, line.indexOf(','));
                    return !all.contains(name) || saved.contains(name);
                }).collect(Collectors.joining("\n", "", "\n"));
    }

    private Scenario scenario(String id) throws IOException {
        return mapper.readValue(Files.readString(SCENARIOS.resolve(id + ".json")), Scenario.class);
    }

    private static Recorder run(Scenario scenario, Set<OutputGroup> leftOut) {
        Recorder recorder = new Recorder() {
            @Override
            public Set<OutputGroup> leftOut() {
                return leftOut;
            }
        };
        new LegacyEngine(1).run(scenario, recorder);
        return recorder;
    }

    private static long spilledBytes(Scenario scenario, Set<OutputGroup> leftOut) {
        long[] bytes = {-1};
        new LegacyEngine(1).run(scenario, new Recorder() {
            @Override
            public Set<OutputGroup> leftOut() {
                return leftOut;
            }

            @Override
            public void table(String name, List<Column> columns) {
                bytes[0] = Math.max(bytes[0], SpillScope.current().bytes());
            }
        });
        return bytes[0];
    }
}
