package br.remoto.cli;

import br.remoto.storage.JsonCodec;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code --without} of {@code remoto run} and {@code remoto sweep} (issue #255): the files of the groups that
 * are left out are not written, the manifest says so, the other files and the measures are those of the
 * complete run, and what cannot be done is refused before anything runs. The outputs themselves are compared
 * over every public scenario in {@code LeftOutOutputsTest}, in remoto-core.
 */
class LeftOutCommandTest {

    private static final String SCENARIO = Path.of("..", "scenarios", "legacy-soleus-contraction.json").toString();

    @TempDir
    Path tmp;

    @Test
    void aRunLeavesOutWhatItIsToldToAndItsManifestSaysSo() throws Exception {
        Path complete = tmp.resolve("complete");
        Path partial = tmp.resolve("partial");
        assertThat(execute("run", SCENARIO, "--duration-ms", "40", "-o", complete.toString()).code()).isZero();
        assertThat(execute("run", SCENARIO, "--duration-ms", "40", "-o", partial.toString(),
                "--without", "emg,membrane").code()).isZero();

        Map<String, String> all = results(complete);
        Map<String, String> some = results(partial);
        assertThat(all.keySet()).as("the complete run has what the other leaves out")
                .anyMatch(n -> n.startsWith("emg-")).anyMatch(n -> n.startsWith("sinais-"));
        Map<String, String> expected = new TreeMap<>(all);
        expected.keySet().removeIf(n -> n.startsWith("emg-") || n.startsWith("sinais-"));
        assertThat(some.keySet()).isEqualTo(expected.keySet());
        expected.remove("catalogo.csv.gz"); // it lists what was saved
        expected.forEach((name, text) -> assertThat(some.get(name)).as(name).isEqualTo(text));
        assertThat(some.get("catalogo.csv.gz")).contains("forca-SOL").doesNotContain("emg-SOL").doesNotContain("sinais-");

        assertThat(manifest(partial).without()).containsExactly("emg", "membrane");
        assertThat(manifest(partial).scenarioSha256()).as("the choice is of the run, not of the scenario")
                .isEqualTo(manifest(complete).scenarioSha256());
        assertThat(manifest(partial).engineVersion()).isEqualTo(manifest(complete).engineVersion());
        assertThat(Files.readString(complete.resolve("manifest.json"))).as("a complete run has the manifest it had")
                .doesNotContain("without");
    }

    @Test
    void aSweepMeasuresTheSameAndKeepsOnlyWhatItSaves() throws Exception {
        String[] sweep = {"sweep", SCENARIO, "--param", "durationMs", "--values", "40", "--measure",
                "n=count(disparos-SOL)"};
        Path complete = tmp.resolve("complete");
        Path partial = tmp.resolve("partial");
        assertThat(execute(with(sweep, "-o", complete.toString())).code()).isZero();
        assertThat(execute(with(sweep, "-o", partial.toString(), "--keep-runs", "--without", "force,emg,membrane"))
                .code()).isZero();
        assertThat(Files.readString(partial.resolve("sweep.csv"))).isEqualTo(Files.readString(complete.resolve("sweep.csv")));
        assertThat(results(partial.resolve("run-1")).keySet()).contains("disparos-SOL.csv.gz", "tabela-resumo.csv.gz")
                .noneMatch(n -> n.matches("(forca|emg|sinais|articulacao|musculo)-.*|torque.*"));
        RunManifest kept = manifest(partial.resolve("run-1"));
        assertThat(kept.without()).as("a folder that does not have everything says what it does not have")
                .containsExactly("force", "emg", "membrane");
        assertThat(kept.status()).isEqualTo(RunStatus.DONE);

        Path whole = tmp.resolve("whole");
        assertThat(execute(with(sweep, "-o", whole.toString(), "--keep-runs")).code()).isZero();
        assertThat(whole.resolve("run-1").resolve("config.json")).exists();
        assertThat(whole.resolve("run-1").resolve("manifest.json")).as("a complete kept run is as it was").doesNotExist();

        Path design = tmp.resolve("design.csv");
        Files.writeString(design, "durationMs,seed\n40,17\n");
        Path rows = tmp.resolve("rows");
        assertThat(execute("sweep", SCENARIO, "--design", design.toString(), "--measure", "n=count(disparos-SOL)",
                "-o", rows.toString(), "--keep-runs", "--without", "force").code()).isZero();
        assertThat(manifest(rows.resolve("run-1")).without()).as("a kept row of a design has the manifest of a run")
                .containsExactly("force");
    }

    @Test
    void whatCannotBeDoneIsRefusedBeforeAnythingRuns() throws Exception {
        Path out = tmp.resolve("out");
        Outcome unknown = execute("run", SCENARIO, "-o", out.toString(), "--without", "spikes");
        assertThat(unknown.code()).isEqualTo(2);
        assertThat(unknown.err()).contains("--without").contains("force, emg, membrane").contains("always saved");

        Outcome missing = execute("sweep", SCENARIO, "--param", "seed", "--values", "1", "--measure",
                "f=mean(forca-SOL,10,20)", "-o", out.toString(), "--without", "force");
        assertThat(missing.code()).isEqualTo(2);
        assertThat(missing.err()).as("the measure, the output it needs and the group that has it")
                .contains("the measure f").contains("forca-SOL").contains("\"force\"");

        Outcome protocol = execute("sweep", SCENARIO, "--protocol", "force", "--values", "10", "-o", out.toString(),
                "--without", "force");
        assertThat(protocol.code()).as("the measures of a protocol are checked too").isEqualTo(2);

        Path design = tmp.resolve("design.csv");
        Files.writeString(design, "seed\n17\n");
        Outcome row = execute("sweep", SCENARIO, "--design", design.toString(), "--measure", "e=p2p(emg-SOL)", "-o",
                out.toString(), "--without", "emg");
        assertThat(row.code()).isEqualTo(2);
        assertThat(row.err()).contains("emg-SOL");
        assertThat(out).as("nothing ran").doesNotExist();
    }

    private record Outcome(int code, String err) {
    }

    private static Outcome execute(String... args) {
        PrintStream stderr = System.err;
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        try {
            return new Outcome(new CommandLine(new RemotoCli()).execute(args), err.toString(StandardCharsets.UTF_8));
        } finally {
            System.setErr(stderr);
        }
    }

    private static String[] with(String[] args, String... more) {
        List<String> all = new ArrayList<>(Arrays.asList(args));
        all.addAll(List.of(more));
        return all.toArray(String[]::new);
    }

    private static RunManifest manifest(Path run) throws IOException {
        return new JsonCodec().fromBytes(Files.readAllBytes(run.resolve("manifest.json")), RunManifest.class);
    }

    private static Map<String, String> results(Path run) throws IOException {
        Map<String, String> texts = new TreeMap<>();
        try (Stream<Path> files = Files.list(run.resolve("results"))) {
            for (Path file : files.toList()) {
                try (var in = new GZIPInputStream(Files.newInputStream(file))) {
                    texts.put(file.getFileName().toString(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        }
        return texts;
    }
}
