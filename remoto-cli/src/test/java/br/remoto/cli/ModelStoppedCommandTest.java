package br.remoto.cli;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A simulation that reaches a state where the model has no value (issue #198): each command says
 * which muscle, when and at which length, and exits with 4; the manifest says it too, and there is
 * no result to be taken for one.
 */
class ModelStoppedCommandTest {

    private static final String WHY = "model: the Hill muscle SOL has no pennation angle at 0 ms: its fibers are at "
            + "0.97026 of the optimal length, and under 0.984808 there is none";

    @TempDir
    Path tmp;

    private Path scenario;

    /** The soleus with 80 degrees at the optimal length: the first step has no pennation angle. */
    @BeforeEach
    void aSoleusWithNoPennationAngle() throws Exception {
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
        scenario = tmp.resolve("scenario.json");
        write(base, new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings()));
    }

    private void write(Scenario base, LegacyConfig config) throws Exception {
        Files.write(scenario, new JsonCodec().toBytes(new Scenario(null, base.name(), "", base.schemaVersion(),
                base.seed(), 20.0, base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config))));
    }

    @Test
    void runSaysWhyAndLeavesAFailedManifestWithNoResult() throws Exception {
        Path out = tmp.resolve("run");
        Said said = execute("run", scenario.toString(), "-o", out.toString());

        assertThat(said.exit()).isEqualTo(4);
        assertThat(said.err()).contains("the simulation stopped: " + WHY).doesNotContain("unexpected error");
        assertThat(manifest(out)).satisfies(m -> {
            assertThat(m.status()).isEqualTo(RunStatus.FAILED);
            assertThat(m.error()).isEqualTo(WHY);
        });
        assertThat(results(out)).isEmpty();
    }

    /** One point outside the range of the model does not take the others of the batch with it. */
    @Test
    void sweepGoesOnAndSaysWhichRunsStopped() throws Exception {
        Path out = tmp.resolve("sweep");
        Said said = execute("sweep", scenario.toString(), "--param",
                "HILL_TYPE_MUSCULOTENDON_PARAMETERS:CD_MUSCLE=SOL:PENNATION_ANGLE", "--values", "80,28.3",
                "--measure", "f=mean(forca-SOL)", "--seeds", "2", "-o", out.toString());

        assertThat(said.exit()).as(said.err()).isEqualTo(4);
        assertThat(said.err()).contains("2 of 4 simulations stopped, and their measures are empty:")
                .contains("PENNATION_ANGLE = 80.0, seed = ").contains(WHY).doesNotContain("= 28.3, seed = 1: model:");
        List<String> rows = Files.readAllLines(out.resolve("sweep.csv"));
        assertThat(rows).hasSize(5);
        assertThat(rows.subList(1, 3)).allMatch(row -> row.startsWith("80,") && row.endsWith(","));
        assertThat(rows.subList(3, 5)).allMatch(row -> row.matches("28\\.3\\d*,\\d+,[\\d.e-]+"));
        assertThat(Files.readAllLines(out.resolve("sweep-summary.csv")).get(1)).startsWith("80,f,0,");
    }

    @Test
    void aKeptRowOfADesignHasItsFailedManifest() throws Exception {
        Path plan = tmp.resolve("plan.csv");
        Files.writeString(plan, "seed\n7\n8\n");
        Path out = tmp.resolve("design");
        Said said = execute("sweep", scenario.toString(), "--design", plan.toString(), "--keep-runs",
                "--measure", "f=mean(forca-SOL)", "-o", out.toString());

        assertThat(said.exit()).as(said.err()).isEqualTo(4);
        assertThat(said.err()).contains("line 2 of the design, seed = 7: " + WHY)
                .contains("line 3 of the design, seed = 8: " + WHY);
        assertThat(Files.readAllLines(out.resolve("sweep.csv"))).hasSize(3).last().asString().endsWith(",");
        assertThat(manifest(out.resolve("run-1")).status()).isEqualTo(RunStatus.FAILED);
        assertThat(manifest(out.resolve("run-1")).error()).isEqualTo(WHY);
    }

    @Test
    void convergeSaysAtWhichStep() {
        Said said = execute("converge", scenario.toString(), "--seeds", "1");

        assertThat(said.exit()).as(said.err()).isEqualTo(4);
        assertThat(said.err()).contains("the comparison stopped: step 0.05 ms, seed ").contains(WHY);
    }

    /** Any other error of the engine left the manifest as RUNNING for good. */
    @Test
    void anUnexpectedErrorEndsTheManifestToo() throws Exception {
        Scenario base = new JsonCodec().read(scenario, Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        // checked when the engine loads the scenario, not by the validator
        settings.put("hillShortRangeStiffness", Map.of("SOL", List.of(-1.0, 0.0057, 100.0)));
        write(base, new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings));
        Path out = tmp.resolve("unexpected");
        Said said = execute("run", scenario.toString(), "-o", out.toString());

        assertThat(said.exit()).as(said.err()).isEqualTo(1);
        assertThat(manifest(out).status()).isEqualTo(RunStatus.FAILED);
        assertThat(manifest(out).error()).startsWith("unexpected error: ").contains("short-range stiffness");
    }

    // ------------------------------------------------------------------ support

    private record Said(int exit, String err) {
    }

    private static Said execute(String... args) {
        PrintStream before = System.err;
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        try {
            int exit = RemotoCli.commandLine().execute(args);
            return new Said(exit, err.toString(StandardCharsets.UTF_8));
        } finally {
            System.setErr(before);
        }
    }

    private static RunManifest manifest(Path run) {
        return new JsonCodec().read(run.resolve("manifest.json"), RunManifest.class);
    }

    private static List<Path> results(Path run) throws Exception {
        if (!Files.exists(run.resolve("results"))) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(run.resolve("results"))) {
            return files.toList();
        }
    }
}
