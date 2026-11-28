package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O que não pode depender do passo de integração.
 *
 * <p>O ReMoto é um sistema híbrido: equações contínuas integradas por Runge-Kutta de 4ª ordem,
 * mais eventos discretos de limiar detectados só na fronteira do passo. O erro da integração é
 * pequeno — O(h⁴) com τ de membrana em milissegundos —, mas o da detecção de evento não é: um pico
 * que cruza o limiar <i>entre</i> duas amostras não existe, e refinar o passo muda quais
 * cruzamentos marginais aparecem.
 *
 * <p>Por isso este teste <b>não</b> prende tolerância sobre valores. A sensibilidade medida está
 * em {@code campanha/fase2/RESUMO-2-convergencia.md}; congelar um daqueles números como limite
 * seria tratar o estado de hoje como o certo, que é o erro que o golden master de 2016 cometeu.
 * Quem quiser o veredito do seu cenário roda {@code remoto converge}.
 *
 * <p>O que <b>é</b> defeito, e é o que este teste pega: o <b>conjunto</b> de saídas mudar com o
 * passo. O {@code Sample} tinha um contador de decimação compartilhado por todas as unidades
 * motoras guardadas, então com o passo pela metade metade das curvas de força por unidade deixava
 * de existir — e {@code LegacyResults.series} descarta reserva vazia sem avisar. Este teste falha
 * na versão anterior do {@code Sample}.
 */
class StepConvergenceTest {

    /** O cenário público, que é o que as pessoas rodam — não a configuração do banco legado. */
    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Test
    void oConjuntoDeSaidasNaoDependeDoPasso() throws IOException {
        Scenario base = mapper.readValue(Files.readAllBytes(CENARIO), Scenario.class).withDuration(200);

        Medidas grosso = mede(base.withStep(0.05));
        Medidas fino = mede(base.withStep(0.025));

        assertThat(grosso.forca).as("o cenário 17 tem de produzir força").isNotEmpty();
        assertThat(fino.forca.keySet())
                .as("as mesmas séries de força com o passo pela metade: se alguma falta, a "
                        + "decimação está descartando a série inteira em vez de amostrá-la")
                .isEqualTo(grosso.forca.keySet());
        assertThat(fino.disparos.keySet())
                .as("os mesmos núcleos com trem de disparos")
                .isEqualTo(grosso.disparos.keySet());
    }

    // ----------------------------------------------------------------- medição

    private record Medidas(Map<String, Double> forca, Map<String, Integer> disparos) {
    }

    private static Medidas mede(Scenario scenario) {
        Recorder r = new Recorder();
        new LegacyEngine().run(scenario, r);

        Map<String, Double> forca = new TreeMap<>();
        Map<String, Integer> disparos = new TreeMap<>();

        r.outputs.forEach((nome, csv) -> {
            if (nome.startsWith("forca-")) {
                forca.put(nome.substring("forca-".length()), media(csv));
            } else if (nome.startsWith("disparos-")) {
                disparos.put(nome.substring("disparos-".length()), linhas(csv).size());
            }
        });
        return new Medidas(forca, disparos);
    }

    private static double media(String csv) {
        List<double[]> linhas = linhas(csv);
        if (linhas.isEmpty()) {
            return Double.NaN;
        }
        double soma = 0;
        for (double[] linha : linhas) {
            soma += linha[1];
        }
        return soma / linhas.size();
    }

    private static List<double[]> linhas(String csv) {
        List<double[]> saida = new ArrayList<>();
        String[] partes = csv.split("\n");
        for (int i = 1; i < partes.length; i++) {
            String[] campos = partes[i].split(",");
            if (campos.length >= 2) {
                try {
                    saida.add(new double[]{Double.parseDouble(campos[0]), Double.parseDouble(campos[1])});
                } catch (NumberFormatException ignored) {
                    // linha vazia ou cabeçalho
                }
            }
        }
        return saida;
    }
}
