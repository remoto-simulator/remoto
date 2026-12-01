package br.remoto.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O verificador de convergência: ele existe para que ninguém publique um número sensível ao passo
 * sem saber que ele é sensível, então o que importa é o veredito e o motivo, não o formato.
 */
class ConvergeCommandTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");

    @Test
    void comparaOsPassosEDaUmVeredito() throws Exception {
        Resultado r = roda("--duration-ms", "30", "--refinements", "2", "--threads", "1");

        // 0 = estável, 3 = sensível: os dois são respostas, o que não pode é erro
        assertThat(r.codigo).isIn(0, 3);
        assertThat(r.saida).contains("cenário", "ms simulados", "seed");
        assertThat(r.saida).contains("núcleo", "força (grosso)", "força (fino)");
        assertThat(r.saida).containsAnyOf("ESTÁVEL", "SENSÍVEL AO PASSO");
    }

    @Test
    void umRefinamentoSoNaoDaParaComparar() throws Exception {
        Resultado r = roda("--refinements", "1");

        assertThat(r.codigo).isEqualTo(2);
        assertThat(r.erro).contains("ao menos 2");
    }

    /**
     * O piso de ruído é a diferença entre a ferramenta dizer algo verdadeiro e algo falso.
     *
     * <p>Refinar o passo dobra os sorteios dos geradores estocásticos e troca a realização, então
     * parte da variação entre dois passos é sorteio e não discretização. Medido em 29/11/2026:
     * num cenário de realização fixa a convergência é de ordem 1,01 e o erro no passo padrão é de
     * 0,15%; no mesmo cenário com Poisson e aferentes a primeira divisão dá 1,71% ± 1,20. Sem o
     * piso, esta ferramenta chamava a segunda de "sensível ao passo".
     */
    @Test
    void oPisoDeRuidoEntraNoRelatorio() throws Exception {
        Resultado r = roda("--duration-ms", "30", "--refinements", "2", "--threads", "1",
                "--seeds", "2");

        assertThat(r.saida)
                .as("o piso tem de aparecer com quantas sementes e em que passo foi medido")
                .contains("piso de ruído", "2 sementes");
    }

    @Test
    void comSementeUnicaOComandoAvisaQueNaoSeparouSorteioDePasso() throws Exception {
        Resultado r = roda("--duration-ms", "30", "--refinements", "2", "--threads", "1",
                "--seeds", "1");

        assertThat(r.saida)
                .as("sem piso de ruído o veredito não distingue sorteio de discretização, e isso "
                        + "tem de estar dito quando o veredito é de sensibilidade")
                .doesNotContain("piso de ruído:");
        if (r.codigo == 3) {
            assertThat(r.saida).contains("--seeds 1 desligou o piso");
        }
    }

    @Test
    void aToleranciaEntraNoRelatorio() throws Exception {
        Resultado r = roda("--duration-ms", "30", "--refinements", "2", "--threads", "1",
                "--tolerance", "0.25");

        assertThat(r.saida).contains("0.25%");
    }

    // ----------------------------------------------------------------- the measurement window

    private static final Path H_REFLEX = Path.of("..", "scenarios", "ia880-h-reflex-conditioning.json");
    private static final Path WATANABE = Path.of("..", "scenarios", "remoto-42-jn-watanabe-and-kohn-2015.json");

    /**
     * The measures are taken in the scenario's own window: from the start of its first timed input
     * to the end of the run. Until December 2026 it was the whole run for every scenario (and, in
     * Phase 2, a fixed first second), so a scenario with a late input was measured over the
     * silence before it. Here both nerves are stimulated from 20 ms in a 100 ms run.
     */
    @Test
    void theWindowStartsWhereTheScenariosFirstInputStarts() throws Exception {
        Resultado r = rodaCom(H_REFLEX, "--refinements", "2", "--threads", "1", "--seeds", "1");

        assertThat(r.codigo).as(r.erro).isIn(0, 3);
        assertThat(r.saida).as("the report says where it measured, and why there")
                .contains("janela de medição: 20 a 100 ms", "a primeira entrada com janela começa em 20 ms");
    }

    /**
     * Phase 2 measured scenario 42 over its first second, and its descending command starts at
     * 3 s: two empty windows compared, and a verdict about nothing. Now the tool refuses, before
     * simulating, and says what to do.
     */
    @Test
    void aRunThatEndsBeforeTheScenarioStartsIsRefused() throws Exception {
        Resultado r = rodaCom(WATANABE, "--duration-ms", "1000", "--refinements", "2", "--threads", "1");

        assertThat(r.codigo).as("an error of use, not a verdict").isEqualTo(2);
        assertThat(r.erro).contains("começa em 3000 ms", "termina em 1000 ms", "não há o que medir");
        assertThat(r.saida).as("nothing was simulated").doesNotContain("de parede");
    }

    @Test
    void aScenarioWithoutTimedInputsIsMeasuredOverTheWholeRun() throws Exception {
        Resultado r = roda("--duration-ms", "30", "--refinements", "2", "--threads", "1", "--seeds", "1");

        assertThat(r.saida).contains("janela de medição: 0 a 30 ms", "a execução inteira");
    }

    @Test
    void theWindowCanBeGivenByHand() throws Exception {
        Resultado r = roda("--duration-ms", "30", "--refinements", "2", "--threads", "1", "--seeds", "1",
                "--window-ms", "10:");

        assertThat(r.saida).contains("janela de medição: 10 a 30 ms (dada em --window-ms)");
    }

    @Test
    void aMalformedWindowIsRefusedWithTheReason() throws Exception {
        assertThat(roda("--duration-ms", "30", "--window-ms", "abc").erro).contains("INÍCIO:FIM");
        assertThat(roda("--duration-ms", "30", "--window-ms", "20:10").erro).contains("depois do início");
        assertThat(roda("--duration-ms", "30", "--window-ms", "10:40").erro).contains("depois do fim da execução");
        assertThat(roda("--duration-ms", "30", "--window-ms", "10:40").codigo).isEqualTo(2);
    }

    /** Half open, [from, to): a sample at the end of one window is not counted in the next one too. */
    @Test
    void theWindowIncludesItsStartAndExcludesItsEnd() {
        ConvergeCommand.Window w = new ConvergeCommand.Window(20, 100, "");
        assertThat(w.contains(20)).isTrue();
        assertThat(w.contains(19.95)).isFalse();
        assertThat(w.contains(99.95)).isTrue();
        assertThat(w.contains(100)).isFalse();
    }

    private record Resultado(int codigo, String saida, String erro) {
    }

    private static Resultado roda(String... opcoes) throws Exception {
        return rodaCom(CENARIO, opcoes);
    }

    private static Resultado rodaCom(Path cenario, String... opcoes) throws Exception {
        String[] args = new String[opcoes.length + 1];
        args[0] = cenario.toString();
        System.arraycopy(opcoes, 0, args, 1, opcoes.length);

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ByteArrayOutputStream erro = new ByteArrayOutputStream();
        PrintStream antesOut = System.out;
        PrintStream antesErr = System.err;
        int codigo;
        try {
            System.setOut(new PrintStream(saida, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(erro, true, StandardCharsets.UTF_8));
            codigo = new CommandLine(new RemotoCli()).execute(prefixa(args));
        } finally {
            System.setOut(antesOut);
            System.setErr(antesErr);
        }
        return new Resultado(codigo, saida.toString(StandardCharsets.UTF_8),
                erro.toString(StandardCharsets.UTF_8));
    }

    private static String[] prefixa(String[] args) {
        String[] com = new String[args.length + 1];
        com[0] = "converge";
        System.arraycopy(args, 0, com, 1, args.length);
        return com;
    }
}
