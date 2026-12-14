package br.remoto.cli;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.Hashing;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@code remoto sweep --design FILE.csv} (issue #121): a batch with one row per simulation, each with
 * its own parameters and seed, for simulation-based inference (issue #112) and the sensitivity
 * analysis (issue #131). What cannot change: each row comes out as the simulation of its scenario
 * run alone, byte for byte, and without {@code --design} the sweep is that of before.
 */
class SweepDesignTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
    private static final String TRACT = "NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN";

    @TempDir
    Path tmp;

    private Path file(String name, String content) throws Exception {
        Path file = tmp.resolve(name);
        Files.writeString(file, content);
        return file;
    }

    @Test
    void aDesignIsReadWithItsQuotesSeparatorsAndComments() throws Exception {
        Path csv = file("plan.csv", "﻿# three runs of the tract\n\"" + TRACT + "\",durationMs,seed\n"
                + "3.5,60,17\n\n4.25, 80 ,5\n# the first again\n3.5,60,17\n");
        Path semicolons = file("plan-br.csv", "\"" + TRACT + "\";seed\r\n3.5;1\r\n-2e-1;2\r\n");
        Path tabs = file("plan.tsv", "durationMs\t" + TRACT + "\n60\t.5\n");

        DesignFile plan = DesignFile.read(csv);
        assertThat(plan.names()).as("the columns of the parameters, as the header writes them, without seed")
                .containsExactly(TRACT, "durationMs");
        assertThat(plan.seeded()).isTrue();
        assertThat(plan.rows()).hasSize(3);
        assertThat(plan.rows().get(1).cells()).as("the cells as the file writes them, trimmed")
                .containsExactly("4.25", "80");
        assertThat(plan.rows().get(1).values()).containsExactly(4.25, 80);
        assertThat(plan.rows().get(1).seed()).isEqualTo(5L);
        assertThat(plan.rows().stream().map(DesignFile.Row::line)).as("the line of each row in the file")
                .containsExactly(3, 5, 7);

        DesignFile br = DesignFile.read(semicolons);
        assertThat(br.names()).as("semicolons and CRLF, as a spreadsheet saves it").containsExactly(TRACT);
        assertThat(br.rows().get(1).values()).containsExactly(-0.2);
        DesignFile tsv = DesignFile.read(tabs);
        assertThat(tsv.seeded()).as("no seed column: every row runs with the seed of the scenario").isFalse();
        assertThat(tsv.rows().get(0).seed()).isNull();
        assertThat(tsv.rows().get(0).values()).containsExactly(60, 0.5);
    }

    @Test
    void whatIsWrongWithADesignIsSaid() throws Exception {
        String head = "\"" + TRACT + "\",seed\n";
        assertThatThrownBy(() -> DesignFile.read(file("empty.csv", "# nothing\n\n")))
                .hasMessageContaining("está vazio");
        assertThatThrownBy(() -> DesignFile.read(file("head.csv", head))).hasMessageContaining("só tem o cabeçalho");
        assertThatThrownBy(() -> DesignFile.read(file("twice.csv", "seed,durationMs,seed\n1,60,2\n")))
                .hasMessageContaining("aparece duas vezes");
        assertThatThrownBy(() -> DesignFile.read(file("blank.csv", "seed,,durationMs\n1,2,60\n")))
                .hasMessageContaining("coluna 2 do cabeçalho está vazia");
        assertThatThrownBy(() -> DesignFile.read(file("address.csv", "NERVE:PTN,seed\n1,2\n")))
                .as("a column that is not a parameter").hasMessageContaining("linha 1").hasMessageContaining("NERVE:PTN");
        assertThatThrownBy(() -> DesignFile.read(file("unquoted.csv", TRACT + ",seed\n3.5,1\n")))
                .as("an address with commas and no quotes is cut at its commas").hasMessageContaining("linha 1");
        assertThatThrownBy(() -> DesignFile.read(file("comma.csv", head + "3,5,1\n")))
                .as("a decimal comma splits the cell").hasMessageContaining("linha 2")
                .hasMessageContaining("3 células").hasMessageContaining("ponto");
        assertThatThrownBy(() -> DesignFile.read(file("comma-br.csv", "\"" + TRACT + "\";seed\n3,5;1\n")))
                .hasMessageContaining("\"3,5\" não é um número");
        for (String cell : List.of("NaN", "Infinity", "12f", "0x1p3", "")) {
            assertThatThrownBy(() -> DesignFile.read(file("cell.csv", head + cell + ",1\n")))
                    .as("%s is not a number of a design", cell).hasMessageContaining("não é um número");
        }
        assertThatThrownBy(() -> DesignFile.read(file("seed.csv", head + "3.5,1.5\n")))
                .hasMessageContaining("coluna seed").hasMessageContaining("não é um número inteiro");
        assertThatThrownBy(() -> DesignFile.read(file("open.csv", "\"" + TRACT + ",seed\n3.5,1\n")))
                .hasMessageContaining("aspas abertas");
        assertThatThrownBy(() -> DesignFile.read(file("after.csv", "\"" + TRACT + "\"x,seed\n3.5,1\n")))
                .hasMessageContaining("depois das aspas");
    }

    /**
     * Three rows of scenario 17, two parameters and the seed, the third the first again. Each row
     * is checked against its scenario edited here, apart from the code that sets the parameters of
     * a batch, and run alone: its results are those of {@code remoto run}, file by file and byte by
     * byte, and its measures those of a sweep of that one scenario. A row that repeats another gives
     * the same, so nothing is carried from one simulation of the batch to the next. The intervals of
     * the tract are whole, as the engine reads that column (3.5 runs as 3), and other than the 3 ms
     * of the file, which the first row is checked not to give.
     */
    @Test
    void eachRowIsTheSimulationOfItsScenarioRunAlone() throws Exception {
        Path plan = file("plan.csv", "\"" + TRACT + "\",durationMs,seed\n4,60,17\n5,80,5\n4,60,17\n");
        Path out = tmp.resolve("design");
        String[] measures = {"--measure", "f=mean(forca-SOL)", "--measure", "n=count(disparos-SOL)"};

        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", plan.toString(), "--keep-runs",
                "-o", out.toString()}, measures)).isZero();

        List<String> lines = Files.readAllLines(out.resolve("sweep.csv"));
        assertThat(lines).hasSize(4);
        assertThat(lines.get(0)).as("the parameters, the seed, the engine, the measures")
                .isEqualTo("\"" + TRACT + "\",durationMs,seed,engineVersion,f,n");
        assertThat(lines.subList(1, 4)).as("the parameters as the file writes them, in its order, and the seed")
                .map(line -> String.join(",", Arrays.asList(line.split(",")).subList(0, 3)))
                .containsExactly("4,60,17", "5,80,5", "4,60,17");
        assertThat(lines.get(3)).as("the first row again").isEqualTo(lines.get(1));
        assertThat(lines.get(2)).isNotEqualTo(lines.get(1));

        Path file17 = tmp.resolve("file-17");
        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--param", "seed", "--values", "17",
                "--duration-ms", "60", "-o", file17.toString()}, measures)).isZero();
        assertThat(measuresOf(lines.get(1))).as("the tract of the first row changes the run")
                .isNotEqualTo(measuresOf(Files.readAllLines(file17.resolve("sweep.csv")).get(1)));

        double[][] rows = {{4, 60, 17}, {5, 80, 5}, {4, 60, 17}};
        JsonCodec json = new JsonCodec();
        Scenario base = RemotoCli.readScenario(SCENARIO);
        for (int k = 0; k < rows.length; k++) {
            Path alone = tmp.resolve("alone-" + (k + 1) + ".json");
            Files.write(alone, json.toBytes(edited(base, rows[k][0], rows[k][1], (long) rows[k][2])));
            Path run = tmp.resolve("run-" + (k + 1));
            Path one = tmp.resolve("one-" + (k + 1));
            assertThat(execute(new String[] {"run", alone.toString(), "-o", run.toString()})).isZero();
            assertThat(execute(new String[] {"sweep", alone.toString(), "--param", "seed", "--values",
                    Long.toString((long) rows[k][2]), "-o", one.toString()}, measures)).isZero();

            Path kept = out.resolve("run-" + (k + 1));
            assertThat(outputs(kept)).as("row %d: the SHA-256 of each output, decompressed, is that of the run"
                    + " alone", k + 1).isEqualTo(outputs(run)).isNotEmpty();
            String alone1 = Files.readAllLines(one.resolve("sweep.csv")).get(1);
            assertThat(measuresOf(lines.get(k + 1))).as("row %d measures what the sweep of its scenario measures", k + 1)
                    .isEqualTo(measuresOf(alone1));

            // the kept row is a run like the one of remoto run: its manifest names its config.json
            RunManifest manifest = json.read(kept.resolve("manifest.json"), RunManifest.class);
            RunManifest single = json.read(run.resolve("manifest.json"), RunManifest.class);
            assertThat(manifest.status()).isEqualTo(RunStatus.DONE);
            assertThat(manifest.scenarioSha256()).as("row %d: the SHA-256 of its config.json", k + 1)
                    .isEqualTo(Hashing.sha256Hex(Files.readAllBytes(kept.resolve("config.json"))))
                    .as("row %d: the scenario of the run alone", k + 1).isEqualTo(single.scenarioSha256());
            assertThat(manifest.seed()).isEqualTo((long) rows[k][2]);
            assertThat(manifest.engineVersion()).isEqualTo(single.engineVersion());
            assertThat(lines.get(k + 1).split(",")[3]).as("row %d: the engine in sweep.csv", k + 1)
                    .isEqualTo(single.engineVersion());
        }
    }

    /** A design may go through subjects (issue #123): each kept row names its seed of the subject. */
    @Test
    void aKeptRowNamesTheSeedOfItsSubject() throws Exception {
        Path plan = file("subjects.csv", "settings.subjectSeed,durationMs\n7,20\n8,20\n");
        Path out = tmp.resolve("subjects");

        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", plan.toString(), "--keep-runs",
                "-o", out.toString()}, "--measure", "n=count(disparos-SOL)")).isZero();

        JsonCodec json = new JsonCodec();
        for (int k = 0; k < 2; k++) {
            RunManifest manifest = json.read(out.resolve("run-" + (k + 1)).resolve("manifest.json"), RunManifest.class);
            assertThat(manifest.subjectSeed()).as("row %d", k + 1).isEqualTo(7L + k);
        }
    }

    /** Without a column seed, every row runs with the seed of the scenario, or that of --seed. */
    @Test
    void withoutAColumnSeedEveryRowHasTheSeedOfTheScenario() throws Exception {
        Path plan = file("plan.csv", "durationMs\n20\n30\n");
        Path out = tmp.resolve("design");

        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", plan.toString(), "--seed", "9",
                "--measure", "n=count(disparos-SOL)", "-o", out.toString()})).isZero();

        List<String> lines = Files.readAllLines(out.resolve("sweep.csv"));
        assertThat(lines.get(0)).isEqualTo("durationMs,seed,engineVersion,n");
        assertThat(lines.subList(1, 3)).map(line -> String.join(",", Arrays.asList(line.split(",")).subList(0, 2)))
                .containsExactly("20,9", "30,9");
        assertThat(out.resolve(SweepSummary.FILE)).as("a design has no summary of repetitions").doesNotExist();
    }

    /** What cannot run as the help says is refused with exit code 2, before anything runs. */
    @Test
    void aDesignThatCannotRunIsRefusedBeforeAnythingRuns() throws Exception {
        Path plan = file("plan.csv", "durationMs,seed\n20,1\n");
        Path late = file("late.csv", "durationMs,seed\n20,1\n30,2\n-5,3\n");
        Path table = file("table.csv", "NERVE:CD_NERVE=XYZ:PEAK\n10\n");
        Path series = file("series.csv", "durationMs,settings.tractSeries.DT:CM_ext\n20,1\n30,140\n");
        String[] design = {"sweep", SCENARIO.toString(), "--design", plan.toString(), "--measure",
                "n=count(disparos-SOL)"};
        List<String[]> refused = List.of(
                new String[] {"--param", "seed", "--values", "1"},
                new String[] {"--values", "1"},
                new String[] {"--range", "1:2:1"},
                new String[] {"--seeds", "2"},
                new String[] {"--protocol", "hm"},
                new String[] {"--seed", "4"},
                new String[] {"--duration-ms", "40"});
        int i = 0;
        for (String[] extra : refused) {
            Path out = tmp.resolve("refused-" + i++);
            String[] args = Stream.concat(Arrays.stream(design), Arrays.stream(extra)).toArray(String[]::new);
            assertThat(execute(args, "-o", out.toString())).as("--design with %s", String.join(" ", extra))
                    .isEqualTo(2);
            assertThat(out).doesNotExist();
        }
        Path none = tmp.resolve("no-measure");
        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", plan.toString(), "-o",
                none.toString()})).as("no measure").isEqualTo(2);
        Path lateOut = tmp.resolve("late");
        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", late.toString(), "--measure",
                "n=count(disparos-SOL)", "-o", lateOut.toString()})).as("a duration below zero in the third row")
                .isEqualTo(2);
        Path tableOut = tmp.resolve("table");
        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", table.toString(), "--measure",
                "n=count(disparos-SOL)", "-o", tableOut.toString()})).as("a nerve the scenario does not have")
                .isEqualTo(2);
        Path seriesOut = tmp.resolve("series");
        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", series.toString(), "--measure",
                "n=count(disparos-SOL)", "-o", seriesOut.toString()}))
                .as("a number where the engine reads a series, found when the scenario loads").isEqualTo(2);
        List<Path> outs = new ArrayList<>(List.of(none, lateOut, tableOut, seriesOut));
        for (String name : List.of("seed", "engineVersion", "durationMs")) {
            Path named = tmp.resolve("measure-" + name);
            assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--design", plan.toString(), "--measure",
                    name + "=count(disparos-SOL)", "-o", named.toString()}))
                    .as("a measure with the name of a column of sweep.csv, %s", name).isEqualTo(2);
            outs.add(named);
        }
        assertThat(outs).as("nothing ran").allMatch(p -> !Files.exists(p));
    }

    /**
     * Scenario 17 with the mean interval of its tract, its duration and its seed set by hand, from
     * the tables of the file: what a person would save to run that simulation alone.
     */
    private static Scenario edited(Scenario base, double meanMs, double durationMs, long seed) {
        LegacyConfig config = LegacyJson.toConfig(base.legacy());
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        LegacyConfig.Table types = tables.get("NEURON_TYPE");
        int nucleus = types.columns().indexOf("CD_NUCLEUS");
        int type = types.columns().indexOf("CD_NEURON_TYPE");
        int mean = types.columns().indexOf("MEAN");
        List<List<Object>> rows = new ArrayList<>();
        int changed = 0;
        for (List<Object> row : types.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if ("DT".equals(row.get(nucleus)) && "CM_ext".equals(row.get(type))) {
                copy.set(mean, meanMs == Math.rint(meanMs) ? (Object) (int) meanMs : meanMs);
                changed++;
            }
            rows.add(copy);
        }
        assertThat(changed).as("the tract of scenario 17").isEqualTo(1);
        tables.put("NEURON_TYPE", new LegacyConfig.Table(types.columns(), rows));
        LegacyConfig changedConfig = new LegacyConfig(config.format(), config.idConfiguration(), tables,
                config.settings());
        return new Scenario(base.id(), base.name(), base.description(), base.schemaVersion(), seed, durationMs,
                base.stepMs(), base.engine(), LegacyJson.toMap(changedConfig));
    }

    /**
     * The SHA-256 of each output of a run, decompressed, by name: how a run redone is checked against
     * the one recorded, since the .gz files themselves may differ between machines.
     */
    private static Map<String, String> outputs(Path run) throws Exception {
        Map<String, String> hashes = new TreeMap<>();
        for (String name : names(run.resolve("results"))) {
            try (InputStream in = new GZIPInputStream(Files.newInputStream(run.resolve("results").resolve(name)))) {
                hashes.put(name, Hashing.sha256Hex(in.readAllBytes()));
            }
        }
        return hashes;
    }

    private static List<String> names(Path dir) throws Exception {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    /** The last two cells of a row of sweep.csv: the two measures. */
    private static String measuresOf(String line) {
        return line.substring(line.lastIndexOf(',', line.lastIndexOf(',') - 1) + 1);
    }

    private static int execute(String[] first, String... rest) {
        String[] args = Arrays.copyOf(first, first.length + rest.length);
        System.arraycopy(rest, 0, args, first.length, rest.length);
        return new CommandLine(new RemotoCli()).execute(args);
    }
}
