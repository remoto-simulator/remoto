package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A carga da tarefa de posição é uma fração da contração voluntária máxima, e passou a ter faixa.
 *
 * <p>O defeito: o campo não tinha validação nenhuma e o valor é multiplicado direto por 79 N·m
 * em {@code PositionTaskAnkle}. O rótulo diz "fraction of the MVC" e está certo — o padrão é 0,15
 * e os cenários usam 0,1 —, mas o nome herdado da propriedade é {@code percentageOfMVC}, e é o
 * nome que convida ao erro: quem digitasse 15 pensando em "15%" receberia 15 × 79 = 1185 N·m de
 * carga, cem vezes a pretendida, sem aviso nenhum.
 */
class MvcFractionClampTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-25-position-task.json");

    private static Configuration configuracao() {
        Scenario s = new JsonCodec().read(CENARIO, Scenario.class);
        return LegacyConfigurations.load(LegacyJson.toConfig(s.legacy()));
    }

    private static double aposSalvar(String digitado) {
        Configuration conf = configuracao();
        LegacyScreen tela = LegacyScreens.find("joint").orElseThrow();

        // a chave do formulario e p<parte>.i<item>.<campo>, como LegacyScreen.name a monta:
        // na tela da articulacao o campo esta na parte 0, item 0
        List<String> erros = tela.apply(conf, Map.of(), Map.of("p0.i0.percentageOfMVC", digitado));
        assertThat(erros).as("o formulario tem de ser aceito, nao recusado").isEmpty();

        return conf.getpercentageOfMVC();
    }

    @Test
    void quinzePensandoEmPorCentoNaoViraCemVezesACarga() {
        assertThat(aposSalvar("15"))
                .as("era o defeito: 15 passava direto e virava 15 × 79 = 1185 N·m")
                .isEqualTo(1.0);
    }

    @Test
    void negativoViraZero() {
        assertThat(aposSalvar("-0.3")).isZero();
    }

    @Test
    void valorDentroDaFaixaPassaIntacto() {
        assertThat(aposSalvar("0.1")).isEqualTo(0.1);
        assertThat(aposSalvar("0.15")).isEqualTo(0.15);
        assertThat(aposSalvar("1")).isEqualTo(1.0);
    }

    @Test
    void aTelaDizAFaixa() {
        ScreenView vista = LegacyScreens.find("joint").orElseThrow().view(configuracao(), Map.of());

        assertThat(vista.notes())
                .as("o grampo sem a nota deixaria a pessoa sem saber por que o valor dela mudou")
                .anySatisfy(n -> assertThat(n).contains("between 0 and 1"));
    }
}
