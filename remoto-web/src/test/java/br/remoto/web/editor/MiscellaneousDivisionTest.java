package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MiscellaneousVO;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A coluna {@code DIVISION} de {@code MISCELLANEOUS} marca <b>onde o grupo termina</b>, para que a
 * tela desenhe um traço depois da linha. Ela não diz que a linha é um título.
 *
 * <p>O defeito: o ReMoto 4 a lia como "esta linha é um título" e trocava a linha inteira por um
 * cabeçalho sem campo, pulando-a também na gravação. Isso escondia <b>oito parâmetros</b>, iguais
 * nos 45 cenários públicos — {@code step}, {@code inRcSomaRefractoryPeriod}, {@code xEndIN_flex},
 * {@code decliningMNtoRC}, {@code thicknessTA}, {@code noiseEMG}, {@code spontaneousRC_cv} e
 * {@code axonVelocitySTD}. Só o passo tem outra tela; os outros sete não eram editáveis em lugar
 * nenhum.
 *
 * <p>E o texto em negrito que aparecia no lugar do campo era a descrição do próprio parâmetro,
 * posta acima do grupo seguinte: "Passo da simulação" parecia o título dos períodos refratários, e
 * "Período refratário absoluto da célula de Renshaw" parecia o título das posições dos núcleos.
 *
 * <p>Que o comportamento era defeito, e não intenção, o próprio código dizia: o tratador de
 * gravação desta tela limita {@code inRcSomaRefractoryPeriod} ao mínimo depois de salvar, e esse
 * limite só faz sentido se o campo pudesse ser editado.
 */
class MiscellaneousDivisionTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "remoto-24-isb-2013-stretch-reflex.json");

    /** As oito propriedades com DIVISION = 1, as mesmas nos 45 cenários públicos. */
    private static final List<String> FIM_DE_GRUPO = List.of(
            "step", "inRcSomaRefractoryPeriod", "xEndIN_flex", "decliningMNtoRC",
            "thicknessTA", "noiseEMG", "spontaneousRC_cv", "axonVelocitySTD");

    private static Configuration configuracao() {
        Scenario s = new JsonCodec().read(CENARIO, Scenario.class);
        return LegacyConfigurations.load(LegacyJson.toConfig(s.legacy()));
    }

    private static LegacyScreen tela() {
        return LegacyScreens.find("miscellaneous").orElseThrow();
    }

    private static List<MiscellaneousVO> parametros(Configuration conf) {
        List<MiscellaneousVO> lista = new ArrayList<>();
        for (Object o : conf.getMiscellaneous()) {
            lista.add((MiscellaneousVO) o);
        }
        return lista;
    }

    @Test
    void asOitoLinhasDeFimDeGrupoTemCampoParaEditar() {
        Configuration conf = configuracao();
        List<MiscellaneousVO> params = parametros(conf);
        ScreenView.Section secao = tela().view(conf, Map.of()).sections().get(0);

        for (String propriedade : FIM_DE_GRUPO) {
            int i = indiceDe(params, propriedade);
            String chave = chave(i);

            assertThat(secao.rows())
                    .as("%s é um parâmetro com valor, não um título: tem de aparecer com campo",
                            propriedade)
                    .anySatisfy(linha -> assertThat(linha.cells())
                            .anySatisfy(c -> assertThat(c.name()).isEqualTo(chave)));
        }
    }

    @Test
    void nenhumaLinhaDestaTelaEhTitulo() {
        ScreenView.Section secao = tela().view(configuracao(), Map.of()).sections().get(0);

        assertThat(secao.rows())
                .as("a tabela MISCELLANEOUS não tem linha de título: toda linha é um parâmetro")
                .noneMatch(ScreenView.Row::header);
    }

    @Test
    void oFimDoGrupoEhMarcadoSemRoubarALinha() {
        Configuration conf = configuracao();
        List<MiscellaneousVO> params = parametros(conf);
        ScreenView.Section secao = tela().view(conf, Map.of()).sections().get(0);

        List<String> marcadas = new ArrayList<>();
        for (int i = 0; i < secao.rows().size(); i++) {
            if (secao.rows().get(i).endsGroup()) {
                marcadas.add(params.get(i).getProperty());
            }
        }
        assertThat(marcadas)
                .as("a separação é desenhada depois destas linhas, e só delas")
                .containsExactlyInAnyOrderElementsOf(FIM_DE_GRUPO);
    }

    @Test
    void oPeriodoRefratarioDaRenshawPodeSerMudado() {
        Configuration conf = configuracao();
        int i = indiceDe(parametros(conf), "inRcSomaRefractoryPeriod");

        assertThat(conf.getMiscellaneous("inRcSomaRefractoryPeriod"))
                .as("o valor do cenário 24, antes de mexer")
                .isEqualTo(1.0);

        List<String> erros = tela().apply(conf, Map.of(),
                Map.of(chave(i), "2.5"));

        assertThat(erros).as("o formulário tem de ser aceito, não recusado").isEmpty();
        assertThat(conf.getMiscellaneous("inRcSomaRefractoryPeriod"))
                .as("era o defeito: a gravação pulava a linha e o valor digitado se perdia")
                .isEqualTo(2.5);
    }

    @Test
    void cadaUmaDasOitoChegaAConfiguracaoESozinha() {
        for (String propriedade : FIM_DE_GRUPO) {
            Configuration conf = configuracao();
            List<MiscellaneousVO> linhas = parametros(conf);
            int i = indiceDe(linhas, propriedade);
            // os VO são os mesmos objetos depois de gravar: o antes tem de ser uma cópia
            List<Double> antes = linhas.stream().map(MiscellaneousVO::getValue).toList();
            double novo = conf.getMiscellaneous(propriedade) + 0.125;

            List<String> erros = tela().apply(conf, Map.of(), Map.of(chave(i), String.valueOf(novo)));

            assertThat(erros).as("%s: o formulário tem de ser aceito", propriedade).isEmpty();
            assertThat(conf.getMiscellaneous(propriedade))
                    .as("%s tem de chegar à configuração", propriedade)
                    .isEqualTo(novo);

            // e nenhuma outra linha pode ter se mexido junto
            List<MiscellaneousVO> depois = parametros(conf);
            for (int j = 0; j < depois.size(); j++) {
                if (j == i) {
                    continue;
                }
                assertThat(depois.get(j).getValue())
                        .as("mudar %s não pode mexer em %s", propriedade, depois.get(j).getProperty())
                        .isEqualTo(antes.get(j));
            }
        }
    }

    @Test
    void oCoeficienteDeVariacaoDaVelocidadeDoAxonioPodeSerMudado() {
        Configuration conf = configuracao();
        int i = indiceDe(parametros(conf), "axonVelocitySTD");

        List<String> erros = tela().apply(conf, Map.of(),
                Map.of(chave(i), "0.04"));

        assertThat(erros).isEmpty();
        assertThat(conf.getMiscellaneous("axonVelocitySTD")).isEqualTo(0.04);
    }

    /**
     * A chave que o navegador envia, montada à mão de propósito: é o formato de fio
     * {@code p<parte>.i<item>.<campo>}, e o teste prende esse formato em vez de perguntá-lo ao
     * código que está sendo testado.
     */
    private static String chave(int item) {
        return "p0.i" + item + ".value";
    }

    private static int indiceDe(List<MiscellaneousVO> params, String propriedade) {
        for (int i = 0; i < params.size(); i++) {
            if (propriedade.equals(params.get(i).getProperty())) {
                return i;
            }
        }
        throw new AssertionError("cenário 24 não tem o parâmetro " + propriedade);
    }
}
