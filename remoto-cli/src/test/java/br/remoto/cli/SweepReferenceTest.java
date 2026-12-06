package br.remoto.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The per-unit measures of {@code remoto sweep} and the reference file of a coverage. */
class SweepReferenceTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");

    @TempDir
    Path tmp;

    private Path file(String name, String content) throws Exception {
        Path file = tmp.resolve(name);
        Files.writeString(file, content);
        return file;
    }

    @Test
    void theColumnComesByNameByNumberOrByDefault() throws Exception {
        Path csv = file("units.csv", "# decomposed units, 20 % MVC\nunit,rate,cv2\n1,8.5,0.11\n2,10.25,0.13\n3,,0.2\n");

        ReferenceFile byName = ReferenceFile.read(csv + ":cv2", "rate");
        assertThat(byName.column()).isEqualTo("cv2");
        assertThat(byName.values()).containsExactly(0.11, 0.13, 0.2);
        assertThat(ReferenceFile.read(csv + ":2", "cv2").values()).as("a number counts the columns from 1; the"
                + " empty cell is a unit without that quantity, skipped").containsExactly(8.5, 10.25);
        assertThat(ReferenceFile.read(csv.toString(), "rate").values()).as("without a column, the one named as"
                + " the quantity").containsExactly(8.5, 10.25);
        assertThat(ReferenceFile.read(csv + ":RATE", "cv2").column()).as("the name of the header as it is there")
                .isEqualTo("rate");
    }

    @Test
    void aFileOfOneColumnNeedsNoHeader() throws Exception {
        Path plain = file("rates.txt", "8.5\n10.25\n\n12\n");
        Path excel = file("rates-br.csv", "\uFEFFtaxa;cv\r\n8.5;0.1\r\n10.25;0.2\r\n");

        assertThat(ReferenceFile.read(plain.toString(), "rate").values()).containsExactly(8.5, 10.25, 12);
        assertThat(ReferenceFile.read(plain.toString(), "rate").column()).isEqualTo("1");
        assertThat(ReferenceFile.read(excel + ":taxa", "rate").values()).as("semicolons, a byte order mark and"
                + " CRLF, as a spreadsheet saves it").containsExactly(8.5, 10.25);
    }

    @Test
    void whatIsWrongWithTheFileIsSaid() throws Exception {
        Path csv = file("units.csv", "unit,rate,cv2\n1,8.5,0.11\n2,10.25,0.13\n");
        Path comma = file("decimal.csv", "taxa;cv\n8,5;0,1\n10,25;0,2\n");
        Path one = file("one.csv", "rate\n8.5\n");

        assertThatThrownBy(() -> ReferenceFile.read(tmp.resolve("absent.csv").toString(), "rate"))
                .hasMessageContaining("não encontrado");
        assertThatThrownBy(() -> ReferenceFile.read(csv + ":taxa", "rate")).as("the message lists the columns")
                .hasMessageContaining("não tem a coluna taxa").hasMessageContaining("unit, rate, cv2");
        assertThatThrownBy(() -> ReferenceFile.read(csv.toString(), "isicv")).as("three columns and none named as"
                + " the quantity: guessing would compare with the wrong data").hasMessageContaining("diga qual");
        assertThatThrownBy(() -> ReferenceFile.read(comma + ":taxa", "rate")).as("a decimal comma is not read as"
                + " a number 1000 times larger").hasMessageContaining("linha 2").hasMessageContaining("não é um número");
        assertThatThrownBy(() -> ReferenceFile.read(one.toString(), "rate")).hasMessageContaining("pelo menos dois");
    }

    /**
     * Scenario 17 for one second: the soleus motoneurons that fire steadily are measured unit by
     * unit, and the coverage of a reference made of plausible rates is a percentage.
     */
    @Test
    void aBatchMeasuresTheUnitsAndTheirCoverageOfAReference() throws Exception {
        Path reference = file("recorded.csv", "unit,rate\n1,6.5\n2,7.2\n3,8.0\n4,8.8\n5,9.5\n6,10.4\n7,11.6\n8,13\n");
        Path out = tmp.resolve("lote");

        int exit = new CommandLine(new RemotoCli()).execute("sweep", SCENARIO.toString(), "--param", "seed",
                "--values", "1", "--duration-ms", "1000",
                "--measure", "n=units(disparos-SOL,300,1000)",
                "--measure", "taxa=rate(disparos-SOL,300,1000)",
                "--measure", "taxa_dp=rate_sd(disparos-SOL,300,1000)",
                "--measure", "cv=isicv(disparos-SOL,300,1000,300)",
                "--measure", "cv2=cv2(disparos-SOL,300,1000,300)",
                "--measure", "cobertura=rate_coverage(disparos-SOL,300,1000)",
                "--reference", "rate=" + reference + ":rate", "-o", out.toString());

        assertThat(exit).isZero();
        List<String> lines = Files.readAllLines(out.resolve("sweep.csv"));
        assertThat(lines.get(0)).isEqualTo("seed,n,taxa,taxa_dp,cv,cv2,cobertura");
        String[] cells = lines.get(1).split(",", -1);
        assertThat(cells).as("one cell per measure, none empty: the units fired enough to be measured")
                .hasSize(7).doesNotContain("");
        assertThat(Double.parseDouble(cells[1])).as("motoneurons that fired").isGreaterThan(10);
        assertThat(Double.parseDouble(cells[2])).as("median discharge rate of a soleus motoneuron, Hz")
                .isBetween(3.0, 40.0);
        assertThat(Double.parseDouble(cells[4])).as("ISI CV, a fraction and not a percentage").isBetween(0.0, 1.5);
        assertThat(Double.parseDouble(cells[5])).as("ISI CV2").isBetween(0.0, 1.5);
        assertThat(Double.parseDouble(cells[6])).as("coverage, %").isBetween(0.0, 100.0);
    }

    @Test
    void aCoverageWithoutItsReferenceStopsBeforeRunning() throws Exception {
        Path reference = file("recorded.csv", "rate\n6.5\n7.2\n8.0\n");
        CommandLine cli = new CommandLine(new RemotoCli());

        assertThat(cli.execute("sweep", SCENARIO.toString(), "--param", "seed", "--values", "1",
                "--measure", "cv2_coverage(disparos-SOL)", "-o", tmp.resolve("a").toString()))
                .as("no reference at all").isEqualTo(2);
        assertThat(cli.execute("sweep", SCENARIO.toString(), "--param", "seed", "--values", "1",
                "--measure", "cv2_coverage(disparos-SOL)", "--reference", "rate=" + reference,
                "-o", tmp.resolve("b").toString()))
                .as("a reference of another quantity is not borrowed").isEqualTo(2);
        assertThat(cli.execute("sweep", SCENARIO.toString(), "--param", "seed", "--values", "1",
                "--measure", "rate(disparos-SOL)", "--reference", "rate=" + reference,
                "-o", tmp.resolve("c").toString()))
                .as("a reference no measure uses is a mistake in the command, said before running").isEqualTo(2);
        assertThat(cli.execute("sweep", SCENARIO.toString(), "--protocol", "hm", "--values", "0",
                "--reference", "rate=" + reference, "-o", tmp.resolve("d").toString()))
                .as("the ready protocols have their own measures").isEqualTo(2);
        assertThat(tmp.resolve("a")).as("nothing ran").doesNotExist();
    }
}
