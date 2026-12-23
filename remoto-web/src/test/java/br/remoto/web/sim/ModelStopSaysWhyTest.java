package br.remoto.web.sim;

import br.remoto.core.engine.Engines;
import br.remoto.core.engine.MemoryGuard;
import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.model.ModelStoppedException;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.UserLocks;
import br.remoto.storage.run.FileRunRepository;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import br.remoto.web.config.RemotoProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * When the model has no value from an instant on, the run fails with the muscle, the instant and the
 * length in its manifest, which is what the API gives, and the page says it in both languages (issue
 * #198). As {@link MemoryStopSaysWhereTest}: the service runs, and the regular expressions of
 * {@code showFailure} are read from {@code app.js} and applied to the manifest.
 */
class ModelStopSaysWhyTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @TempDir
    Path data;

    @Test
    void theManifestHasTheReasonAndThePageReadsIt() throws Exception {
        RunManifest stored = run();
        assertThat(stored.status()).isEqualTo(RunStatus.FAILED);
        assertThat(stored.error()).startsWith(ModelStoppedException.PREFIX);

        Matcher angle = pageRegex("angle").matcher(stored.error());
        assertThat(angle.find()).as("the page reads: %s", stored.error()).isTrue();
        assertThat(List.of(angle.group(1), angle.group(2), angle.group(3), angle.group(4)))
                .containsExactly("SOL", "0", "0.97026", "0.984808");

        ModelStoppedException other = catchThrowableOfType(ModelStoppedException.class,
                () -> ModelStoppedException.requireFinite(Double.NaN, "force of the tendon", "MG", 2912.35));
        Matcher finite = pageRegex("finite").matcher(other.getMessage());
        assertThat(finite.find()).as("the page reads: %s", other.getMessage()).isTrue();
        assertThat(List.of(finite.group(1), finite.group(2))).containsExactly("2912.35", "force of the tendon, MG");
        assertThat(app()).contains("error.startsWith('" + ModelStoppedException.PREFIX + "')");
    }

    @Test
    void bothLanguagesSayTheMuscleTheInstantAndTheLengths() throws IOException {
        for (String file : List.of("messages.properties", "messages_pt.properties")) {
            Properties texts = new Properties();
            try (Reader in = Files.newBufferedReader(RESOURCES.resolve(file), StandardCharsets.UTF_8)) {
                texts.load(in);
            }
            assertThat(texts.getProperty("js.failed.pennation")).as(file)
                    .contains("{0}").contains("{1} ms").contains("{2}").contains("{3}");
            assertThat(texts.getProperty("js.failed.notFinite")).as(file).contains("{0} ms").contains("{1}");
        }
    }

    /** 20 ms of a public scenario, with 80 degrees of pennation in the soleus: the first step has none. */
    private RunManifest run() throws Exception {
        Scenario base = new JsonCodec().read(Path.of("..", "scenarios", "legacy-hill-muscle.json"), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(base.legacy());
        String hill = "HILL_TYPE_MUSCULOTENDON_PARAMETERS";
        LegacyConfig.Table table = config.tables().get(hill);
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : table.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if ("SOL".equals(row.get(table.columns().indexOf("CD_MUSCLE")))) {
                copy.set(table.columns().indexOf("PENNATION_ANGLE"), 80);
            }
            rows.add(copy);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put(hill, new LegacyConfig.Table(table.columns(), rows));
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), 20.0, base.stepMs(),
                Scenario.ENGINE_LEGACY, LegacyJson.toMap(new LegacyConfig(config.format(), config.idConfiguration(),
                        tables, config.settings())));

        FileRunRepository runs = new FileRunRepository(
                new DataLayout(data, Path.of("..", "scenarios")), new JsonCodec(), new UserLocks());
        RemotoProperties props = new RemotoProperties(data.toString(), "../scenarios", "../docs", "",
                List.of("en"),
                new RemotoProperties.Simulation(1, 2, 20, 20, 200, 1, 0),
                new RemotoProperties.Retention(30, 30),
                new RemotoProperties.Storage(DataSize.ofBytes(0), DataSize.ofBytes(0)),
                new RemotoProperties.Limits(0),
                new RemotoProperties.Python("", java.time.Duration.ofMinutes(10)));
        SimulationService service = new SimulationService(runs, new Engines(List.of(new LegacyEngine(1))),
                new ProgressHub(), props, new MemoryGuard(new MemoryStopSaysWhereTest.GrowingHeap(), 0.8));
        UserId owner = UserId.newSession();
        RunManifest submitted = service.submit(owner, null, scenario);
        RunManifest stored = submitted;
        for (int i = 0; i < 1200 && !stored.status().isTerminal(); i++) {
            Thread.sleep(50);
            stored = runs.find(owner, submitted.runId()).orElseThrow();
        }
        return stored;
    }

    private static String app() throws IOException {
        return Files.readString(RESOURCES.resolve(Path.of("static", "js", "app.js")), StandardCharsets.UTF_8);
    }

    /** The regular expression of {@code const <name> = /.../.exec(error)} in app.js. */
    private static Pattern pageRegex(String name) throws IOException {
        Matcher m = Pattern.compile("const " + name + " = /(.+?)/\\.exec\\(error\\);").matcher(app());
        assertThat(m.find()).as("app.js reads the error with const %s = /.../.exec(error)", name).isTrue();
        return Pattern.compile(m.group(1));
    }
}
