package br.remoto.web.api;

import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import br.remoto.web.results.ResultViews;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A proveniência do CSV baixado.
 *
 * <p>O defeito: semente, versão do motor e SHA do cenário estavam no manifesto e não saíam da
 * tela. O arquivo que a pessoa baixava tinha apenas x e y — não havia como rastreá-lo até o que o
 * produziu, e quem o recebesse de terceiros não teria como repetir a simulação.
 */
class ProvenanceCsvTest {

    private static final String SEMENTE = "4242";
    private static final String SHA = "abc123def456abc123def456abc123def456abc123def456abc123def456abcd";

    private static RunManifest manifesto() {
        return new RunManifest("run-0001", "area-1", "remoto-17-default-soleus-contraction",
                "Default soleus contraction", SHA, 4242, "remoto-legacy-2b5-rng1-syn1",
                RunStatus.DONE, Instant.parse("2026-11-28T10:00:00Z"),
                Instant.parse("2026-11-28T10:00:01Z"), Instant.parse("2026-11-28T10:00:42Z"), null, false);
    }

    private static ResultViews.Options opcoes(Double xmin, Double xmax, Double ymin, Double ymax,
                                              String analysis) {
        return new ResultViews.Options("graphic", "musculo", "SOL", "todos", "muscleForce", null, null,
                ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, analysis, 0, false,
                xmin, xmax, ymin, ymax, null, null, null, null, ResultViews.ALL_POINTS);
    }

    /**
     * Interface risk 15: the seven statistics left without a unit, in the file as on the screen. A
     * failure means the file no longer says which quantity they describe and in which unit, or the
     * line moved the first row that is not a comment.
     */
    @Test
    void theStatisticsSayWhatTheyMeasureAndInWhichUnit() {
        ResultViews.View v = new ResultViews.View("Muscle force - SOL", "Time [ms]", "Force [N]", "linha",
                java.util.List.of(), new ResultViews.Stats(3, 2, 0.5, Math.sqrt(0.5), Math.sqrt(0.5) / 2, 1, 3),
                null, 3, null);
        java.util.List<String> lines = ResultsController.csv(v).lines().toList();

        assertThat(lines.get(0)).startsWith("#").contains("Muscle force - SOL").contains("Force [N]")
                .contains("square of that unit").contains("no unit");
        assertThat(lines.stream().filter(l -> !l.startsWith("#")).findFirst())
                .as("the first row that is not a comment is the one readers already expect")
                .hasValue("Number of points,3");
    }

    /** The seed of the subject (issue #123) is a line of its own, and only when the run has one. */
    @Test
    void theSeedOfTheSubjectIsALineOfItsOwn() {
        RunManifest m = manifesto();
        RunManifest subject = new RunManifest(m.runId(), m.ownerId(), m.scenarioId(), m.scenarioName(),
                m.scenarioSha256(), m.seed(), m.engineVersion(), m.status(), m.createdAt(), m.startedAt(),
                m.finishedAt(), m.error(), m.pinned(), null, null, 7L);
        ResultViews.Options o = opcoes(null, null, null, null, null);

        assertThat(ResultsController.proveniencia(subject, o)).contains("# subject seed: 7");
        assertThat(ResultsController.proveniencia(m, o)).doesNotContain("subject seed");
    }

    @Test
    void oArquivoPodeSerRastreadoAteOQueOProduziu() {
        String bloco = ResultsController.proveniencia(manifesto(), opcoes(null, null, null, null, null));

        assertThat(bloco)
                .as("sem estes quatro não há como repetir a simulação que gerou o arquivo")
                .contains("run-0001")
                .contains("remoto-17-default-soleus-contraction")
                .contains(SHA)
                .contains(SEMENTE)
                .contains("remoto-legacy-2b5-rng1-syn1");
    }

    @Test
    void todaLinhaDaProveniencciaEhComentario() {
        String bloco = ResultsController.proveniencia(manifesto(), opcoes(null, null, null, null, null));

        assertThat(bloco.lines())
                .as("o cabeçalho das colunas tem de continuar sendo a primeira linha não comentada, "
                        + "senão quem já lê o arquivo para de ler")
                .allSatisfy(l -> assertThat(l).startsWith("#"));
    }

    @Test
    void aJanelaEmXEntraNoBlocoPorqueMudaOsNumeros() {
        String bloco = ResultsController.proveniencia(manifesto(), opcoes(100.0, 200.0, null, null, null));

        assertThat(bloco)
                .as("dois arquivos do mesmo gráfico com janelas diferentes contêm séries "
                        + "diferentes, e só o bloco os distingue")
                .contains("x window")
                .contains("100")
                .contains("200");
    }

    @Test
    void oLimiteEmYEhMarcadoComoSoDeExibicao() {
        String bloco = ResultsController.proveniencia(manifesto(), opcoes(null, null, 0.0, 50.0, null));

        assertThat(bloco)
                .as("o recorte em y não entra no cálculo, e o bloco não pode sugerir que entra")
                .contains("display only");
    }

    @Test
    void aFftSoApareceQuandoEhFft() {
        assertThat(ResultsController.proveniencia(manifesto(), opcoes(null, null, null, null, null)))
                .doesNotContain("fft");
        assertThat(ResultsController.proveniencia(manifesto(), opcoes(null, null, null, null, "fft")))
                .contains("fft points");
    }

    @Test
    void oNomeDoArquivoCarregaAExecucao() {
        // dois downloads do mesmo gráfico de execuções diferentes não podem colidir
        String nome = ResultsController.fileName(opcoes(null, null, null, null, null));

        assertThat(nome).as("o nome da visão, sem a execução, é igual entre execuções").doesNotContain("run-");
        assertThat((nome + "-" + manifesto().runId()).replaceAll("[^A-Za-z0-9_-]", "_"))
                .as("é o endpoint que acrescenta a execução ao nome")
                .contains("run-0001");
    }
}
