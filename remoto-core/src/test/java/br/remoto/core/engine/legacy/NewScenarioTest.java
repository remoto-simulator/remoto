package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rule of the persistent calcium current in the public scenarios (issue #226), in a new one and in the files that do not have
 * it (issue #222): the public ones with the pulse membrane and the new ones are written with "sustained", and a file without the
 * rule goes on meaning "original", with the results it always had.
 */
class NewScenarioTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final String RULE = "persistentCalcium";

    static Stream<Path> publicScenarios() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.filter(p -> p.toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /**
     * Which rule each public scenario has: with the pulse membrane, the only one that reads it, that of the article, written in the
     * file. Whoever raises gammaCa in the file, for the command line or pyremoto, has the current that a copy on the site has.
     */
    @ParameterizedTest
    @MethodSource("publicScenarios")
    void aPublicScenarioWithThePulseMembraneSaysSustained(Path file) throws Exception {
        Scenario published = read(file);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(published.legacy()));

        if (ReMoto.mnModelPulse.equals(conf.getCdMotoneuronModel())) {
            assertThat(settings(published)).containsEntry(RULE, "sustained");
        } else {
            assertThat(settings(published).get(RULE)).as("not read; a clone may have that of its source").isIn(null, "sustained");
        }
        assertThat(CalciumRule.runsTheOriginal(published)).isFalse();
    }

    @ParameterizedTest
    @MethodSource("publicScenarios")
    void aCopyOfAPublicScenarioSaysSustainedAndChangesNothingElse(Path file) throws Exception {
        Scenario published = read(file);
        Scenario copy = NewScenario.from(published);

        assertThat(settings(copy)).containsEntry(RULE, "sustained");
        assertThat(ScenarioValidator.validate(copy)).isEmpty();

        Map<String, Object> others = new LinkedHashMap<>(settings(copy));
        others.remove(RULE);
        Map<String, Object> publishedOthers = new LinkedHashMap<>(settings(published));
        publishedOthers.remove(RULE);
        assertThat(others).as("the other settings").isEqualTo(publishedOthers);
        assertThat(copy.legacy().get("tables")).as("the tables").isEqualTo(published.legacy().get("tables"));
        assertThat(copy.schemaVersion()).as("the version of the format").isEqualTo(published.schemaVersion());
        assertThat(NewScenario.from(copy)).as("a copy of the copy").isSameAs(copy);
    }

    /** The rule counts only with the current on, and the public scenarios have it off or the other membrane. */
    @ParameterizedTest
    @ValueSource(strings = {"legacy-soleus-contraction", "legacy-full-model", "legacy-bistability"})
    void thePublicScenarioRunsAsItDidWithoutTheRule(String id) throws Exception {
        Scenario published = read(SCENARIOS.resolve(id + ".json"));
        assertThat(run(withRule(published, "sustained"), 40)).isEqualTo(run(withRule(published, null), 40));
    }

    /** What the notice of the command line and of pyremoto is about: the three together. */
    @Test
    void theRuleOfTheOriginalRunsWithThePulseMembraneAndTheCurrentOn() throws Exception {
        Scenario published = read(SCENARIOS.resolve("legacy-soleus-contraction.json"));
        assertThat(CalciumRule.runsTheOriginal(withLevel(published, 0.3, null))).as("a file without the rule").isTrue();
        assertThat(CalciumRule.runsTheOriginal(withLevel(published, 0.3, "original"))).isTrue();
        assertThat(CalciumRule.runsTheOriginal(withLevel(published, 0.3, "sustained"))).isFalse();
        assertThat(CalciumRule.runsTheOriginal(withLevel(published, 0, "original"))).as("with the current off").isFalse();
        assertThat(CalciumRule.runsTheOriginal(withRule(read(SCENARIOS.resolve("legacy-bistability.json")), null)))
                .as("the continuous membrane, with gammaCa 0.3").isFalse();
    }

    /**
     * A file stored before the rule existed, or while it was written only when it was not the default, with the pulse
     * membrane and the current on. The digest was that of the engine before the default changed (nap1-jst1, 2026-12-26) until
     * the noise of the EMG changed (wno1, with 0.175 in the scenario, issue #241), and then until the last digits of the signals
     * did (exp1, issue #253). It changes only with a suffix of the engine that reaches this scenario, or with the scenario, and
     * never because of what the file means.
     */
    @Test
    void aFileWithoutTheRuleKeepsItsResult() throws Exception {
        Scenario old = withLevel(read(SCENARIOS.resolve("legacy-soleus-contraction.json")), 0.3, null);
        String before = run(old, 200);

        assertThat(before).as("the result it had before the default changed")
                .isEqualTo("8f299441b4779c27ccad2c7f41e84719a82d22ed363fafcb48b7730f299d09bd");
        assertThat(before).as("the same as with the rule of the original written")
                .isEqualTo(run(withLevel(old, 0.3, "original"), 200));
        assertThat(before).as("and not that of the other rule, which this run tells apart")
                .isNotEqualTo(run(withLevel(old, 0.3, "sustained"), 200));

        assertThat(settings(NewScenario.from(old))).as("a new scenario made from it says the rule it was running with")
                .containsEntry(RULE, "original");
    }

    /** What the editor does with it: opens it as "original", and writes that on the first save. */
    @Test
    void savingAFileWithoutTheRuleWritesOriginal() throws Exception {
        LegacyConfig old = LegacyJson.toConfig(withLevel(read(SCENARIOS.resolve("legacy-soleus-contraction.json")), 0.3, null).legacy());
        Configuration conf = LegacyConfigurations.load(old);
        assertThat(conf.getPersistentCalcium()).isEqualTo("original");
        assertThat(LegacyConfigurations.store(conf, old).settings()).containsEntry(RULE, "original");
    }

    @Test
    void theRuleThatAScenarioHasStays() throws Exception {
        for (String rule : new String[] {"original", "sustained"}) {
            Scenario chosen = withLevel(read(SCENARIOS.resolve("legacy-soleus-contraction.json")), 0, rule);
            assertThat(NewScenario.from(chosen)).as(rule).isSameAs(chosen);
        }
    }

    private static Scenario read(Path file) throws IOException {
        return new JsonCodec().fromBytes(Files.readAllBytes(file), Scenario.class);
    }

    private static Map<String, Object> settings(Scenario scenario) {
        return LegacyJson.toConfig(scenario.legacy()).settings();
    }

    private static String run(Scenario scenario, double ms) throws Exception {
        Recorder recorder = new Recorder();
        new LegacyEngine().run(scenario.withDuration(ms), recorder);
        return recorder.sha256();
    }

    /** The scenario with another neuromodulation level, and with the rule given or, with null, as it is. */
    private static Scenario withLevel(Scenario s, double gammaCa, String rule) {
        LegacyConfig config = LegacyJson.toConfig(s.legacy());
        LegacyConfig.Table table = config.tables().get("MISCELLANEOUS");
        int property = table.columns().indexOf("PROPERTY");
        table.rows().stream().filter(row -> ReMoto.gammaCa.equals(row.get(property))).findFirst().orElseThrow()
                .set(table.columns().indexOf("VALUE"), java.math.BigDecimal.valueOf(gammaCa));
        return withRule(new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), s.durationMs(), s.stepMs(),
                s.engine(), LegacyJson.toMap(config)), rule);
    }

    /** The scenario with this rule, or without any. */
    private static Scenario withRule(Scenario s, String rule) {
        LegacyConfig config = LegacyJson.toConfig(s.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.remove(RULE);
        if (rule != null) {
            settings.put(RULE, rule);
        }
        return new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), s.durationMs(), s.stepMs(), s.engine(),
                LegacyJson.toMap(new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings)));
    }
}
