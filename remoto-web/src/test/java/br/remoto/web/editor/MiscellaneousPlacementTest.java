package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MiscellaneousVO;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * As constantes da tabela {@code MISCELLANEOUS}, cada uma na tela do que ela regula (pedido de
 * 01/12/2026). No site antigo eram todas uma lista só, a tela "Miscellaneous", dentro de Parâmetros
 * biomecânicos: períodos refratários dos neurônios, disparo espontâneo das células de Renshaw,
 * ruído do EMG e espessura dos músculos, declínio das sinapses de Renshaw, dispersão dos axônios.
 * A tabela e os cenários não mudam: só onde cada valor é editado.
 *
 * <p>Este teste substitui o {@code MiscellaneousDivisionTest}, que garantia que a tela antiga
 * mostrava com campo as oito linhas de fim de grupo (o ReMoto 4 as tinha tomado por títulos e as
 * escondia). A garantia continua, mais forte: toda constante tem um campo, numa tela só, e o valor
 * digitado chega à configuração sem mexer em nenhuma outra.
 */
class MiscellaneousPlacementTest {

    private static final Path CENARIO =
            Path.of("..", "scenarios", "legacy-isometric-contraction-four-muscles.json");

    /** Where each constant is now: the screen and, in it, the part of the constants, which holds for all. */
    private static final Map<String, List<String>> TELAS = new LinkedHashMap<>();

    static {
        TELAS.put("motoneuron", List.of("mnSomaRefractoryPeriod", "mnAxonRefractoryPeriod",
                "thresholdSTD", "thresholdCaSTD", "gammaCa"));
        TELAS.put("interneuron", List.of("inRcSomaRefractoryPeriod", "inIaSomaRefractoryPeriod",
                "inIbSomaRefractoryPeriod", "gIISomaRefractoryPeriod", "spontaneousRC_mean", "spontaneousRC_cv"));
        TELAS.put("sensory", List.of("afAxonRefractoryPeriod"));
        TELAS.put("synapse", List.of("decliningRCtoMN", "decliningMNtoRC"));
        TELAS.put("motorunit", List.of("thicknessSOL", "thicknessMG", "thicknessLG", "thicknessTA",
                "skinLayer", "tauAttenuation", "cteEnlargement", "noiseEMG"));
        TELAS.put("stimulation", List.of("axonThresholdSTD", "axonVelocitySTD"));
    }

    /** As que já tinham outra tela e só se repetiam na antiga: o passo e as posições dos núcleos. */
    private static final Set<String> EM_OUTRA_TELA = Set.of("step",
            "xIniSOL", "xEndSOL", "xIniMG", "xEndMG", "xIniLG", "xEndLG", "xIniTA", "xEndTA",
            "xIniIN_ext", "xEndIN_ext", "xIniIN_flex", "xEndIN_flex");

    private static Configuration configuracao() {
        Scenario s = new JsonCodec().read(CENARIO, Scenario.class);
        return LegacyConfigurations.load(LegacyJson.toConfig(s.legacy()));
    }

    private static LegacyScreen tela(String id) {
        return LegacyScreens.find(id).orElseThrow();
    }

    /**
     * The part of the constants in a screen: the one whose title says that it holds for all pools,
     * muscles or nerves. It used to be taken as the last part, until the synapse screen got the part
     * of the presynaptic inhibition after it (issue #92). A failure names the screen that has no such
     * part, or more than one.
     */
    private static int constantsPart(LegacyScreen screen) {
        List<ScreenView.Section> sections = screen.view(configuracao(), Map.of()).sections();
        List<Integer> forAll = new ArrayList<>();
        for (int i = 0; i < sections.size(); i++) {
            if (sections.get(i).title() != null && sections.get(i).title().contains("(all ")) {
                forAll.add(i);
            }
        }
        assertThat(forAll).as("the parts of %s that say they hold for all", screen.id()).hasSize(1);
        return forAll.get(0);
    }

    /**
     * A tela "Diversos" não existe mais. Uma
     * falha diz o item que voltou para o menu.
     */
    @Test
    void oMenuNaoTemMaisDiversos() {
        assertThat(LegacyScreens.find("miscellaneous")).as("a tela antiga").isEmpty();
        List<String> todos = new ArrayList<>();
        for (LegacyScreens.MenuGroup g : LegacyScreens.menu()) {
            g.items().forEach(i -> todos.add(i.id()));
        }
        assertThat(todos).doesNotContain("miscellaneous");
        LegacyScreens.MenuGroup biomecanicos = LegacyScreens.menu().stream()
                .filter(g -> g.items().stream().anyMatch(i -> i.id().equals("joint"))).findFirst().orElseThrow();
        assertThat(biomecanicos.items()).extracting(LegacyScreens.MenuItem::id)
                .as("Parâmetros: articulação, músculo e EMG, musculotendão, sem Diversos")
                .contains("joint", "motorunit", "musculotendon").doesNotContain("emg", "miscellaneous");
    }

    /**
     * Toda constante da tabela tem um lugar no editor: numa das telas acima, ou na que já era a
     * dela. Uma falha diz a constante que ficou sem campo, que é o defeito que escondia oito delas.
     */
    @Test
    void todaConstanteTemUmLugar() {
        Set<String> naTabela = new TreeSet<>();
        for (Object o : configuracao().getMiscellaneous()) {
            naTabela.add(((MiscellaneousVO) o).getProperty());
        }
        Set<String> comLugar = new TreeSet<>(EM_OUTRA_TELA);
        TELAS.values().forEach(comLugar::addAll);
        assertThat(comLugar).as("the constants of scenario 24, the same in every public scenario").isEqualTo(naTabela);
    }

    /**
     * Cada tela mostra as suas constantes, na ordem, com o valor do cenário. Uma falha diz a tela e
     * a constante que não aparece ali.
     */
    @Test
    void cadaTelaMostraAsSuasConstantes() {
        Configuration conf = configuracao();
        TELAS.forEach((id, props) -> {
            LegacyScreen tela = tela(id);
            ScreenView.Section secao = tela.view(conf, Map.of()).sections().get(constantsPart(tela));
            assertThat(secao.rows()).as("uma linha por constante em %s", id).hasSize(props.size());
            for (int i = 0; i < props.size(); i++) {
                String chave = chave(constantsPart(tela), i);
                assertThat(secao.rows().get(i).cells()).as("%s em %s", props.get(i), id)
                        .anySatisfy(c -> assertThat(c.name()).isEqualTo(chave));
            }
        });
    }

    /**
     * O valor digitado chega à configuração, e só ele: nenhuma outra constante se mexe. Uma falha
     * diz a constante que não chegou, ou a que mudou junto.
     */
    @Test
    void cadaConstanteChegaAConfiguracaoESozinha() {
        TELAS.forEach((id, props) -> {
            for (int i = 0; i < props.size(); i++) {
                Configuration conf = configuracao();
                String propriedade = props.get(i);
                Map<String, Double> antes = valores(conf);
                double novo = conf.getMiscellaneous(propriedade) + 0.125;
                LegacyScreen tela = tela(id);

                List<String> erros = tela.apply(conf, Map.of(),
                        Map.of(chave(constantsPart(tela), i), String.valueOf(novo)));

                assertThat(erros).as("%s em %s: o formulário tem de ser aceito", propriedade, id).isEmpty();
                assertThat(conf.getMiscellaneous(propriedade)).as("%s chega à configuração", propriedade)
                        .isEqualTo(novo);
                Map<String, Double> depois = valores(conf);
                antes.forEach((p, v) -> {
                    if (!p.equals(propriedade)) {
                        assertThat(depois.get(p)).as("mudar %s não mexe em %s", propriedade, p).isEqualTo(v);
                    }
                });
            }
        });
    }

    /**
     * Os limites que a tela antiga aplicava ao salvar continuam, na tela nova de cada constante: os
     * períodos refratários não ficam abaixo do mínimo, e o nível de neuromodulação fica em [0, 1].
     */
    @Test
    void osLimitesDaTelaAntigaContinuam() {
        Configuration conf = configuracao();
        LegacyScreen inter = tela("interneuron");
        inter.apply(conf, Map.of(), Map.of(chave(constantsPart(inter), 0), "0"));
        assertThat(conf.getMiscellaneous("inRcSomaRefractoryPeriod")).isEqualTo(ReMoto.minRefractoryPeriod);

        LegacyScreen moto = tela("motoneuron");
        moto.apply(conf, Map.of(), Map.of(chave(constantsPart(moto), 4), "3"));
        assertThat(conf.getMiscellaneous("gammaCa")).isEqualTo(1.0);
        moto.apply(conf, Map.of(), Map.of(chave(constantsPart(moto), 0), "0"));
        assertThat(conf.getMiscellaneous("mnSomaRefractoryPeriod")).isEqualTo(ReMoto.minRefractoryPeriod);

        LegacyScreen sens = tela("sensory");
        sens.apply(conf, Map.of(), Map.of(chave(constantsPart(sens), 0), "0"));
        assertThat(conf.getMiscellaneous("afAxonRefractoryPeriod")).isEqualTo(ReMoto.minRefractoryPeriod);
    }

    private static Map<String, Double> valores(Configuration conf) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (Object o : conf.getMiscellaneous()) {
            MiscellaneousVO vo = (MiscellaneousVO) o;
            m.put(vo.getProperty(), vo.getValue());
        }
        return m;
    }

    /**
     * A chave que o navegador envia, montada à mão de propósito: é o formato de fio
     * {@code p<parte>.i<item>.<campo>}, e o teste prende esse formato em vez de perguntá-lo ao
     * código que está sendo testado.
     */
    private static String chave(int parte, int item) {
        return "p" + parte + ".i" + item + ".value";
    }
}
