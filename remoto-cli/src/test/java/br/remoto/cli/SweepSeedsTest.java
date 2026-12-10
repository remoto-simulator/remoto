package br.remoto.cli;

import br.remoto.core.protocol.SampleStats;
import br.remoto.core.protocol.StudentT;
import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.ScenarioParameter;
import br.remoto.core.protocol.Sweep;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * {@code remoto sweep --seeds N} (issue #50): each value repeated with N seeds, the seed of each
 * run in {@code sweep.csv}, and the mean, standard deviation, standard error and 95% confidence
 * interval of each measure in {@code sweep-summary.csv}.
 */
class SweepSeedsTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
    private static final double NAN = Double.NaN;

    @TempDir
    Path tmp;

    /**
     * The 0.975 quantiles of the printed tables of Student's t, to their three decimals, and the
     * closed forms of one and two degrees of freedom: tan(0.475 pi), and 0.95 sqrt(2 / 0.0975).
     */
    @Test
    void theQuantilesOfStudentAreThoseOfTheTables() {
        double[][] table = {{1, 12.706}, {2, 4.303}, {3, 3.182}, {4, 2.776}, {5, 2.571}, {9, 2.262}, {10, 2.228},
                {29, 2.045}, {30, 2.042}, {60, 2.000}, {120, 1.980}};
        for (double[] row : table) {
            assertThat(StudentT.quantile(0.975, (int) row[0])).as("t(0.975) with %d degrees of freedom", (int) row[0])
                    .isCloseTo(row[1], within(0.0005));
        }
        assertThat(StudentT.quantile(0.975, 1)).as("the Cauchy distribution: tan(0.475 pi)")
                .isCloseTo(StrictMath.tan(0.475 * StrictMath.PI), within(1e-12));
        assertThat(StudentT.quantile(0.975, 2)).as("two degrees of freedom: 0.95 sqrt(2 / (1 - 0.95^2))")
                .isCloseTo(0.95 * Math.sqrt(2 / (1 - 0.95 * 0.95)), within(1e-12));
        assertThat(StudentT.quantile(0.975, 100_000)).as("many degrees of freedom: the normal, 1.95996")
                .isCloseTo(1.95996, within(1e-4));
        assertThat(StudentT.quantile(0.025, 9)).as("symmetric").isEqualTo(-StudentT.quantile(0.975, 9));
        assertThat(StudentT.quantile(0.5, 4)).isZero();
        assertThatThrownBy(() -> StudentT.quantile(0.975, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Four samples, 1 to 4, worked out by hand: mean 2.5; squared deviations 2.25 + 0.25 + 0.25 +
     * 2.25 = 5, over n - 1 = 3, so the standard deviation is sqrt(5/3) = 1.2909944; the standard
     * error is that over sqrt(4), 0.6454972; and the interval is 2.5 -+ 3.1824463 x 0.6454972 =
     * 2.5 -+ 2.0542603, from 0.4457397 to 4.5542603.
     */
    @Test
    void theSummaryOfSamplesIsTheOneWorkedOutByHand() {
        SampleStats s = SampleStats.of(new double[] {1, 2, 3, 4});
        assertThat(s.n()).isEqualTo(4);
        assertThat(s.mean()).isEqualTo(2.5);
        assertThat(s.sd()).isCloseTo(1.2909944, within(1e-7));
        assertThat(s.se()).isCloseTo(0.6454972, within(1e-7));
        assertThat(s.low()).isCloseTo(0.4457397, within(1e-7));
        assertThat(s.high()).isCloseTo(4.5542603, within(1e-7));

        SampleStats one = SampleStats.of(new double[] {NAN, 7, NAN});
        assertThat(one.n()).as("a run without the measure does not count").isEqualTo(1);
        assertThat(one.mean()).isEqualTo(7);
        assertThat(new double[] {one.sd(), one.se(), one.low(), one.high()})
                .as("one sample has no spread: not a spread of zero").containsOnly(NAN);
        SampleStats none = SampleStats.of(new double[] {NAN, NAN});
        assertThat(none.n()).isZero();
        assertThat(none.mean()).isNaN();
        SampleStats same = SampleStats.of(new double[] {5, 5, 5});
        assertThat(new double[] {same.sd(), same.se(), same.low(), same.high()}).containsExactly(0, 0, 5, 5);
    }

    /** The two files as they are written: the numbers as sweep.csv writes them, an empty cell where there is none. */
    @Test
    void theFilesHaveTheSeedOfEachRunAndTheSummaryOfEachValue() throws Exception {
        Sweep sweep = new Sweep(ScenarioParameter.parse("NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN"),
                List.of(10.0, 12.5), List.of(Measure.parse("f=mean(forca-SOL)"), Measure.parse("n=count(disparos-SOL)")));
        List<Sweep.Row> rows = List.of(
                new Sweep.Row(10, new double[] {1, 7}), new Sweep.Row(10, new double[] {2, 7}),
                new Sweep.Row(10, new double[] {3, 7}), new Sweep.Row(10, new double[] {4, 7}),
                new Sweep.Row(12.5, new double[] {NAN, 10}), new Sweep.Row(12.5, new double[] {NAN, 10}),
                new Sweep.Row(12.5, new double[] {NAN, 10}), new Sweep.Row(12.5, new double[] {6, 10}));
        List<Long> seeds = List.of(17L, 18L, 19L, 20L, 17L, 18L, 19L, 20L);

        StringBuilder runs = new StringBuilder();
        SweepSummary.writeRuns(sweep, rows, seeds, runs);
        assertThat(runs.toString().split("\n", -1)).startsWith(
                "\"NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN\",seed,f,n", "10,17,1,7", "10,18,2,7")
                .contains("12.5000,17,,10", "12.5000,20,6,10");

        StringBuilder summary = new StringBuilder();
        SweepSummary.writeSummary(sweep, rows, 4, summary);
        assertThat(summary.toString()).isEqualTo(String.join("\n",
                "\"NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN\",measure,n,mean,sd,se,ci95_low,ci95_high",
                "10,f,4,2.50000,1.29099,0.645497,0.445740,4.55426",
                "10,n,4,7,0,0,7,7",
                "12.5000,f,1,6,,,,",
                "12.5000,n,4,10,0,0,10,10",
                ""));
        assertThatThrownBy(() -> SweepSummary.writeSummary(sweep, rows, 3, new StringBuilder()))
                .as("runs that are not whole groups of the repetitions").isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Scenario 17 for 60 and 80 ms, three seeds each, twice: the same seeds give the same files,
     * byte for byte. The seeds are those of the scenario plus 0, 1 and 2, the summary is that of
     * the rows of sweep.csv, and the first repetition of each value is the run without --seeds,
     * with no summary written there.
     */
    @Test
    void theSameSeedsGiveTheSameSummaryAndTheFirstIsTheRunWithoutSeeds() throws Exception {
        Path a = tmp.resolve("a");
        Path b = tmp.resolve("b");
        Path plain = tmp.resolve("plain");
        String[] batch = {"sweep", SCENARIO.toString(), "--param", "durationMs", "--values", "60,80",
                "--measure", "f=mean(forca-SOL)", "--measure", "n=count(disparos-SOL)"};

        assertThat(execute(batch, "--seeds", "3", "-o", a.toString())).isZero();
        assertThat(execute(batch, "--seeds", "3", "-o", b.toString())).isZero();
        assertThat(execute(batch, "-o", plain.toString())).isZero();

        List<String> runs = Files.readAllLines(a.resolve("sweep.csv"));
        assertThat(runs).hasSize(7);
        assertThat(runs.get(0)).isEqualTo("durationMs,seed,f,n");
        assertThat(runs.stream().skip(1).map(line -> line.split(",")[0] + "/" + line.split(",")[1]))
                .containsExactly("60/17", "60/18", "60/19", "80/17", "80/18", "80/19");
        assertThat(Files.readString(b.resolve(SweepSummary.FILE))).as("the same seeds, the same summary")
                .isEqualTo(Files.readString(a.resolve(SweepSummary.FILE)));
        assertThat(Files.readString(b.resolve("sweep.csv"))).isEqualTo(Files.readString(a.resolve("sweep.csv")));

        List<String> summary = Files.readAllLines(a.resolve(SweepSummary.FILE));
        assertThat(summary.get(0)).isEqualTo("durationMs,measure,n,mean,sd,se,ci95_low,ci95_high");
        assertThat(summary).hasSize(5);
        for (int v = 0; v < 2; v++) {
            double[] forces = new double[3];
            for (int r = 0; r < 3; r++) {
                forces[r] = Double.parseDouble(runs.get(1 + 3 * v + r).split(",")[2]);
            }
            String[] f = summary.get(1 + 2 * v).split(",", -1);
            assertThat(f[1]).isEqualTo("f");
            assertThat(f[2]).isEqualTo("3");
            assertThat(Double.parseDouble(f[3])).as("the mean of the three rows")
                    .isCloseTo(Arrays.stream(forces).average().orElseThrow(), within(1e-4 * Math.abs(forces[0])));
            assertThat(Double.parseDouble(f[4])).as("other seeds, other draws: a spread").isPositive();
            assertThat(Double.parseDouble(f[6])).isLessThan(Double.parseDouble(f[3]));
            assertThat(Double.parseDouble(f[7])).isGreaterThan(Double.parseDouble(f[3]));
        }

        List<String> firsts = new ArrayList<>();
        firsts.add("durationMs,f,n");
        for (int v = 0; v < 2; v++) {
            String[] cells = runs.get(1 + 3 * v).split(",", -1);
            firsts.add(cells[0] + "," + cells[2] + "," + cells[3]);
        }
        assertThat(Files.readAllLines(plain.resolve("sweep.csv"))).as("repetition 0 is the run without --seeds,"
                + " and without --seeds sweep.csv has no seed column").isEqualTo(firsts);
        assertThat(plain.resolve(SweepSummary.FILE)).as("no summary without --seeds").doesNotExist();
    }

    /** The ready protocols share the loop: the H/M curve with two seeds, each run kept with its seed. */
    @Test
    void aProtocolRepeatsWithItsSeedsToo() throws Exception {
        Path out = tmp.resolve("hm");

        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--protocol", "hm", "--values", "40",
                "--seeds", "2", "--seed", "5", "--keep-runs"}, "-o", out.toString())).isZero();

        List<String> runs = Files.readAllLines(out.resolve("sweep.csv"));
        assertThat(runs.get(0)).isEqualTo("NERVE:CD_NERVE=PTN:PEAK,seed,M_p2p[mV],H_p2p[mV],M_motoneuronios,"
                + "H_motoneuronios");
        assertThat(runs.subList(1, 3)).allMatch(line -> line.startsWith("40,"));
        assertThat(runs.get(1)).as("--seed is the first seed").startsWith("40,5,");
        assertThat(runs.get(2)).startsWith("40,6,");
        assertThat(Files.readString(out.resolve("run-2").resolve("config.json"))).as("run-2 is row 2")
                .containsPattern("\"seed\"\\s*:\\s*6\\b");
        assertThat(Files.readAllLines(out.resolve(SweepSummary.FILE))).hasSize(5)
                .allMatch(line -> line.startsWith("NERVE") || line.startsWith("40,"));
    }

    /** A --seeds that cannot run as the help says is refused before anything runs, with exit code 2. */
    @Test
    void aSeedsThatCannotRunIsRefused() {
        String[] batch = {"sweep", SCENARIO.toString(), "--measure", "f=mean(forca-SOL)"};

        assertThat(execute(batch, "--param", "seed", "--values", "1,2", "--seeds", "2", "-o", tmp.resolve("a").toString()))
                .as("the values of --param seed are already the seeds").isEqualTo(2);
        assertThat(execute(batch, "--param", "durationMs", "--values", "60", "--seeds", "0", "-o",
                tmp.resolve("b").toString())).as("no seed at all").isEqualTo(2);
        assertThat(execute(batch, "--param", "durationMs", "--values", "60", "--seeds", "2", "--seed",
                Long.toString(Long.MAX_VALUE), "-o", tmp.resolve("c").toString()))
                .as("the second seed would be past the largest long").isEqualTo(2);
        assertThat(tmp.resolve("a")).as("nothing ran").doesNotExist();
        assertThat(tmp.resolve("b")).doesNotExist();
        assertThat(tmp.resolve("c")).doesNotExist();
    }

    private static int execute(String[] first, String... rest) {
        String[] args = Arrays.copyOf(first, first.length + rest.length);
        System.arraycopy(rest, 0, args, first.length, rest.length);
        return new CommandLine(new RemotoCli()).execute(args);
    }
}
