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

    private record Resultado(int codigo, String saida, String erro) {
    }

    private static Resultado roda(String... opcoes) throws Exception {
        String[] args = new String[opcoes.length + 1];
        args[0] = CENARIO.toString();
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
