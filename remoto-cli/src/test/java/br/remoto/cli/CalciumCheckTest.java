package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The warning of the original rule of the persistent calcium current (issue #226), in each command that runs a scenario. */
class CalciumCheckTest {

    private static final Path PUBLIC = Path.of("..", "scenarios", "legacy-soleus-contraction.json");

    @TempDir
    Path tmp;

    @Test
    void aRunWithTheRuleOfTheOriginalSaysSoAndCompletes() throws Exception {
        for (String rule : new String[] {null, "original"}) {
            Path out = tmp.resolve("run-" + rule);
            assertThat(said("run", file(0.3, rule), "-o", out.toString(), "--duration-ms", "20")).containsOnlyOnce(CalciumCheck.WARNING);
            assertThat(out.resolve("manifest.json")).content().contains("DONE");
        }
    }

    @Test
    void theRuleOfTheArticleAndTheCurrentOffAreQuiet() throws Exception {
        assertThat(said("run", file(0.3, "sustained"), "-o", tmp.resolve("a").toString(), "--duration-ms", "20")).doesNotContain("warning:");
        assertThat(said("run", file(0, "original"), "-o", tmp.resolve("b").toString(), "--duration-ms", "20")).doesNotContain("warning:");
        assertThat(said("run", PUBLIC.toString(), "-o", tmp.resolve("c").toString(), "--duration-ms", "20")).doesNotContain("warning:");
    }

    /** The batch may be what turns the current on, and the scenario then says nothing: the values of the batch count. */
    @Test
    void aBatchThatTurnsTheCurrentOnSaysSoOnce() throws Exception {
        String[] batch = {"--param", "MISCELLANEOUS:PROPERTY=gammaCa:VALUE", "--values", "0,0.2,0.3", "--measure", "max(forca-SOL)",
            "--duration-ms", "20"};
        assertThat(said(sweep(file(0, null), "on", batch))).containsOnlyOnce(CalciumCheck.WARNING);
        assertThat(said(sweep(PUBLIC.toString(), "public", batch))).as("the public file has the other rule").doesNotContain("warning:");

        Path design = Files.writeString(tmp.resolve("design.csv"), "MISCELLANEOUS:PROPERTY=gammaCa:VALUE,seed\n0,1\n0.3,2\n");
        assertThat(said(sweep(file(0, null), "design", "--design", design.toString(), "--measure", "max(forca-SOL)", "--duration-ms", "20")))
                .containsOnlyOnce(CalciumCheck.WARNING);
    }

    /** The study of the step is the one that shows it. */
    @Test
    void theStudyOfTheStepSaysSo() throws Exception {
        assertThat(said("converge", file(0.3, null), "--duration-ms", "20")).containsOnlyOnce(CalciumCheck.WARNING);
    }

    private String[] sweep(String scenario, String out, String... others) {
        String[] all = new String[others.length + 4];
        all[0] = "sweep";
        all[1] = scenario;
        all[2] = "-o";
        all[3] = tmp.resolve("sweep-" + out).toString();
        System.arraycopy(others, 0, all, 4, others.length);
        return all;
    }

    /** What a command writes to standard error; that it ends well is checked here, too. */
    private static String said(String... command) {
        PrintStream before = System.err;
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        int exit;
        try {
            exit = new CommandLine(new RemotoCli()).execute(command);
        } finally {
            System.setErr(before);
        }
        String said = err.toString(StandardCharsets.UTF_8);
        assertThat(exit).as(said).isZero();
        return said;
    }

    /** The public scenario with this level and this rule, or without any. */
    private String file(double gammaCa, String rule) throws Exception {
        JsonCodec json = new JsonCodec();
        Scenario s = json.read(PUBLIC, Scenario.class);
        Map<String, Object> legacy = new LinkedHashMap<>(s.legacy());
        legacy.put("settings", rule == null ? Map.of() : Map.of("persistentCalcium", rule));
        String text = new String(json.toBytes(new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), s.durationMs(),
                s.stepMs(), s.engine(), legacy)), StandardCharsets.UTF_8);
        String level = text.replaceFirst("(?<row>\\[\\s*\"gammaCa\"\\s*,\\s*17\\s*,\\s*\"[^\"]*\"\\s*,\\s*)0(\\.0)?", "${row}" + gammaCa);
        assertThat(level).contains("\"gammaCa\"").matches(t -> gammaCa == 0 || !t.equals(text));
        return Files.writeString(tmp.resolve("scenario-" + gammaCa + "-" + rule + ".json"), level).toString();
    }
}
