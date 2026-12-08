package br.remoto.cli;

import br.remoto.core.engine.Seeds;
import br.remoto.core.model.emg.LayeredEmgNoise;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * {@code remoto emg-noise} (issue #21): it reads a recording in the usual formats, takes the rest
 * segments asked for, and writes levels the screen and the API take. The recording is the
 * layered noise itself, so the levels it must find are the ones it was made with.
 */
class EmgNoiseCommandTest {

    private static final double FS = 2048;

    @TempDir
    Path tmp;

    private record Run(int exit, String out, String err) {
    }

    private static Run run(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        CommandLine cli = new CommandLine(new RemotoCli());
        cli.setOut(new PrintWriter(out));
        cli.setErr(new PrintWriter(err));
        int exit = cli.execute(args);
        return new Run(exit, out.toString(), err.toString());
    }

    private static double param(String out, String name) {
        Matcher m = Pattern.compile("[?&]?" + name + "=([^&\\s]+)").matcher(out);
        assertThat(m.find()).as("%s in the output", name).isTrue();
        return Double.parseDouble(m.group(1));
    }

    /** 12 s of noise at 2048 Hz, in mV, as time and value with a header; rest in the first 4 s and the last 4. */
    private Path recording() throws Exception {
        int n = (int) (12 * FS);
        LayeredEmgNoise.Profile p = new LayeredEmgNoise.Profile(5, -0.5, 10, FS / 2, 3, 60, 20, Double.NaN);
        double[] mv = LayeredEmgNoise.generateMv(p, n, 1000 / FS, Seeds.stream(1, "a"), Seeds.stream(1, "b"),
                Seeds.stream(1, "c"));
        StringBuilder sb = new StringBuilder("t_s,emg_mV\n");
        for (int i = 0; i < n; i++) {
            // a burst of "activity" in the middle, which the rest segments leave out
            double burst = i >= 5 * FS && i < 7 * FS ? 0.5 * Math.sin(i * 0.7) : 0;
            sb.append(String.format(Locale.ROOT, "%.6f,%.9f%n", i / FS, mv[i] + burst));
        }
        Path file = tmp.resolve("rest.csv");
        Files.writeString(file, sb);
        return file;
    }

    @Test
    void theLevelsOfTheRestSegmentsComeOutAsTheScreenTakesThem() throws Exception {
        Run r = run("emg-noise", recording().toString(), "--fs", "2048", "--unit", "mV",
                "--rest", "0:4", "--rest", "8:12");
        assertThat(r.exit()).as(r.err()).isZero();
        assertThat(r.out()).contains("2 trecho(s) de repouso, 8.0 s").contains("frequência detectada")
                .contains("type=biomechanical&nucleus=SOL&graphic=EMG&emgNoiseModel=layered&emgSnrDb=none");
        assertThat(param(r.out(), "emgFloorUv")).isCloseTo(5, within(0.4));
        assertThat(param(r.out(), "emgSlope")).isCloseTo(-0.5, within(0.15));
        assertThat(param(r.out(), "emgMainsUv")).isCloseTo(3, within(0.5));
        assertThat(param(r.out(), "emgMainsHz")).isEqualTo(60);
        assertThat(param(r.out(), "emgAcHz")).isEqualTo(10);
        assertThat(param(r.out(), "emgFloorUpToHz")).isEqualTo(1024);
        assertThat(param(r.out(), "emgDriftUv")).isPositive();
    }

    @Test
    void theBurstOfActivityIsWhyTheRestSegmentsMatter() throws Exception {
        Run all = run("emg-noise", recording().toString(), "--fs", "2048", "--unit", "mV");
        assertThat(all.exit()).as(all.err()).isZero();
        assertThat(param(all.out(), "emgFloorUv")).as("the whole recording, with the burst").isGreaterThan(50);
    }

    @Test
    void aSemicolonFileHasADecimalComma() throws Exception {
        Path file = tmp.resolve("virgula.txt");
        StringBuilder sb = new StringBuilder("# registro de teste\nemg\n");
        LayeredEmgNoise.Profile p = new LayeredEmgNoise.Profile(5, 0, 0, FS / 2, 0, 60, 0, Double.NaN);
        double[] mv = LayeredEmgNoise.generateMv(p, (int) (2 * FS), 1000 / FS, Seeds.stream(2, "a"),
                Seeds.stream(2, "b"), Seeds.stream(2, "c"));
        for (double v : mv) {
            sb.append("0;").append(String.format(Locale.ROOT, "%.6f", v * 1000).replace('.', ',')).append('\n');
        }
        Files.writeString(file, sb);
        Run r = run("emg-noise", file.toString(), "--fs", "2048", "--column", "2", "--mains", "50");
        assertThat(r.exit()).as(r.err()).isZero();
        assertThat(param(r.out(), "emgFloorUv")).isCloseTo(5, within(0.4));
        assertThat(r.out()).contains("frequência dada");
    }

    @Test
    void aBadRequestSaysWhatIsWrong() throws Exception {
        Path file = recording();
        Run shortRest = run("emg-noise", file.toString(), "--fs", "2048", "--unit", "mV", "--rest", "0:0.5");
        assertThat(shortRest.exit()).isEqualTo(2);
        assertThat(shortRest.err()).contains("at least");
        Run outside = run("emg-noise", file.toString(), "--fs", "2048", "--rest", "10:20");
        assertThat(outside.exit()).isEqualTo(2);
        assertThat(outside.err()).contains("fora do registro");
        Run unit = run("emg-noise", file.toString(), "--fs", "2048", "--unit", "nV");
        assertThat(unit.exit()).isEqualTo(2);
        assertThat(unit.err()).contains("unidade desconhecida");
    }
}
