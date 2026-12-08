package br.remoto.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RemotoCliTest {

    @TempDir
    Path tmp;

    @Test
    void rodaUmCenarioPublicoEGravaResultados() {
        Path scenario = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
        Path out = tmp.resolve("saida");

        int exit = new CommandLine(new RemotoCli()).execute("run", scenario.toString(), "-o", out.toString(),
                "--duration-ms", "40");

        assertThat(exit).isZero();
        assertThat(out.resolve("manifest.json")).exists();
        assertThat(out.resolve("config.json")).exists();
        assertThat(out.resolve("results").resolve("forca-SOL.csv.gz")).exists();
        assertThat(out.resolve("results").resolve("disparos-SOL.csv.gz")).exists();
    }

    @Test
    void validaOsCenariosPublicosDoRepositorio() throws Exception {
        try (var files = Files.list(Path.of("..", "scenarios"))) {
            String[] args = files.map(Path::toString).filter(p -> p.endsWith(".json")).toArray(String[]::new);
            String[] cmd = new String[args.length + 1];
            cmd[0] = "validate";
            System.arraycopy(args, 0, cmd, 1, args.length);

            assertThat(new CommandLine(new RemotoCli()).execute(cmd)).isZero();
        }
    }

    @Test
    void cenarioInvalidoRetornaCodigoDeErro() throws Exception {
        Path bad = tmp.resolve("ruim.json");
        Files.writeString(bad, "{\"name\":\"\",\"schemaVersion\":1,\"durationMs\":-1,\"stepMs\":0.05}");

        assertThat(new CommandLine(new RemotoCli()).execute("validate", bad.toString())).isEqualTo(2);
    }
    /** A curva H/M em lote, com duas intensidades: uma linha por simulação em sweep.csv. */
    @Test
    void varreduraGravaUmaLinhaPorSimulacao() throws Exception {
        Path scenario = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
        Path out = tmp.resolve("lote");

        int exit = new CommandLine(new RemotoCli()).execute("sweep", scenario.toString(), "--protocol", "hm",
                "--values", "0,40", "--keep-runs", "-o", out.toString());

        assertThat(exit).isZero();
        java.util.List<String> lines = Files.readAllLines(out.resolve("sweep.csv"));
        assertThat(lines).hasSize(3);
        assertThat(lines.get(0)).isEqualTo("NERVE:CD_NERVE=PTN:PEAK,M_p2p[mV],H_p2p[mV],M_motoneuronios,H_motoneuronios");
        assertThat(lines.get(1)).startsWith("0,");
        // O ",900,3" do fim são os motoneurônios da onda M e os do reflexo H. Era ",900,0" até a
        // correção da perda de carga em eventos sinápticos coincidentes (SynapseGroup.start
        // atribuía ron a partir de um sumOn não recalculado, então o segundo evento do mesmo passo
        // descartava a contribuição do primeiro). O reflexo H é monossináptico — Ia direto no
        // motoneurônio —, logo é a via onde a carga perdida mais pesava: com ela de volta, três
        // motoneurônios passam a cruzar o limiar onde nenhum cruzava, e H_p2p deixa de ser zero.
        // O valor está fixado de propósito, para que mudar de novo apareça.
        assertThat(lines.get(2)).startsWith("40,").endsWith(",900,3");
        assertThat(out.resolve("run-2").resolve("results").resolve("emg-SOL.csv.gz")).exists();
        assertThat(out.resolve("run-2").resolve("config.json")).exists();
    }

    @Test
    void varreduraComParametroOuMedidaInvalidaRetornaCodigoDeErro() {
        Path scenario = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
        CommandLine cli = new CommandLine(new RemotoCli());
        assertThat(cli.execute("sweep", scenario.toString(), "--param", "NERVE:CD_NERVE=XX:PEAK", "--values", "1",
                "--measure", "p2p(emg-SOL)", "-o", tmp.toString())).isEqualTo(2);
        assertThat(cli.execute("sweep", scenario.toString(), "--param", "NERVE:CD_NERVE=PTN:PEAK", "--values", "1",
                "--measure", "media(emg-SOL)", "-o", tmp.toString())).isEqualTo(2);
        assertThat(cli.execute("sweep", scenario.toString(), "--protocol", "hm", "-o", tmp.toString())).isEqualTo(2);
    }

    /**
     * export-legacy writes to ./exported by default and keeps a file that exists, writing nothing,
     * unless --force (issue #61: into scenarios/ it overwrote three corrected public scenarios).
     */
    @Test
    void exportLegacyKeepsTheFilesThatExistUnlessForced() throws Exception {
        assertThat(new ExportLegacyCommand().out).isEqualTo(Path.of("exported"));
        String db = Path.of("..", "legacy-db", "remoto").toString();
        Path out = tmp.resolve("exported");
        CommandLine cli = new CommandLine(new RemotoCli());
        assertThat(cli.execute("export-legacy", "--db", db, "--id", "17", "--out", out.toString())).isZero();
        Path file = out.resolve("remoto-17-default-soleus-contraction.json");
        Files.writeString(file, "kept");

        assertThat(cli.execute("export-legacy", "--db", db, "--id", "17,24", "--out", out.toString())).isEqualTo(2);
        assertThat(Files.readString(file)).isEqualTo("kept");
        try (var files = Files.list(out)) {
            assertThat(files.toList()).as("nothing written").containsExactly(file);
        }

        assertThat(cli.execute("export-legacy", "--db", db, "--id", "17", "--out", out.toString(), "--force"))
                .isZero();
        assertThat(Files.readString(file)).startsWith("{");
    }

    /**
     * A --param on a nerve that is off says so before the batch runs (issue #60), and says nothing
     * when the nerve is on or the column is ACTIVE itself.
     */
    @Test
    void aParamOnANerveThatIsOffIsWarnedAbout() throws Exception {
        br.remoto.storage.JsonCodec json = new br.remoto.storage.JsonCodec();
        br.remoto.core.scenario.Scenario off = json.read(
                Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"),
                br.remoto.core.scenario.Scenario.class);
        br.remoto.core.scenario.Scenario on = json.read(
                Path.of("..", "scenarios", "projectfr-h-reflex-m-wave.json"), br.remoto.core.scenario.Scenario.class);

        assertThat(SweepCommand.inactiveNerve("NERVE:CD_NERVE=PTN:PEAK", off))
                .hasValueSatisfying(w -> assertThat(w).contains("ACTIVE=0", "--protocol hm"));
        assertThat(SweepCommand.inactiveNerve("NERVE:CD_NERVE=PTN:PEAK", on)).isEmpty();
        assertThat(SweepCommand.inactiveNerve("NERVE:CD_NERVE=PTN:ACTIVE", off)).isEmpty();
        assertThat(SweepCommand.inactiveNerve("seed", off)).isEmpty();
    }

    @Test
    void cancelarParaASimulacaoEMarcaOManifesto() throws Exception {
        // O motor consulta isCancelled() na thread do vigia de progresso, não nesta. Enquanto a CLI
        // respondia Thread.currentThread().isInterrupted(), lia a flag da thread errada e nunca
        // cancelava; e, sem capturar a exceção, o manifesto ficava preso em RUNNING.
        Path scenario = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
        Path out = tmp.resolve("cancelada");

        RunCommand cmd = new RunCommand();
        cmd.scenarioFile = scenario;
        cmd.out = out;
        cmd.threads = 1;
        cmd.cancellation = Cancellation.onShutdown();
        cmd.cancellation.cancel();

        assertThat(cmd.call()).as("código de saída de execução cancelada").isEqualTo(130);
        assertThat(out.resolve("manifest.json")).exists();
        assertThat(Files.readString(out.resolve("manifest.json")))
                .as("manifesto de execução cancelada").contains("CANCELED");
        try (var arquivos = Files.list(out.resolve("results"))) {
            assertThat(arquivos).as("execução cancelada não grava resultados").isEmpty();
        }
    }
}
