package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.simulation.setup.Configuration;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Editor de cenários do motor original, no mesmo modelo do site antigo: a configuração é
 * carregada como {@code Configuration}, editada tela a tela pelas mesmas propriedades dos JSPs, e
 * gravada de volta nas tabelas do cenário como o {@code ConfigurationDAO.saveConfiguration}
 * original as gravava, sem banco de dados.
 */
public final class LegacyEditor {

    /** Resultado de uma gravação: as tabelas novas e a duração/passo que a configuração passou a ter. */
    public record Saved(LegacyConfig config, double durationMs, double stepMs) {
    }

    private final LegacyConfig original;
    private final Configuration conf;

    private LegacyEditor(LegacyConfig original) {
        this.original = original;
        this.conf = LegacyConfigurations.load(original);
    }

    /**
     * @param durationMs duração atual do cenário (o cenário manda; a tabela CONFIGURATION é só a origem)
     * @param stepMs     passo atual do cenário
     */
    public static LegacyEditor open(LegacyConfig config, double durationMs, double stepMs) {
        LegacyEditor editor = new LegacyEditor(config);
        editor.conf.setTFin(durationMs);
        editor.conf.setStep(stepMs);
        return editor;
    }

    public ScreenView view(String screenId, Map<String, String> selection) {
        return screen(screenId).view(conf, selection);
    }

    /** The types of a pool that the engine builds (ACTIVE, QUANTITY above zero). */
    public java.util.Set<String> presentTypes(String pool) {
        return LegacyScreens.presentTypes(conf, pool);
    }

    /**
     * The cell types of the screen Neural Elements, item by item in the order of its list:
     * {nucleus, category, type}, as "SOL", "MN", "S". The page draws them as cards
     * ({@code NetworkCards}) without changing the list, its field names or what a save writes.
     */
    public List<String[]> networkKeys() {
        return LegacyScreens.networkItems(conf).stream().map(o -> {
            br.remoto.core.simulation.setup.NeuronVO n = (br.remoto.core.simulation.setup.NeuronVO) o;
            return new String[] {n.getCdNucleus(), n.getCategory(), n.getType()};
        }).toList();
    }

    /**
     * The synapses of the screen Synapses - connections, item by item in the order of its list, for
     * the selection the page shows (the selected values of {@link ScreenView#selectors}). The page
     * draws them as cards by origin ({@code SynapseCards}) without changing the list, its field
     * names or what a save writes.
     */
    public List<SynapseCards.Key> synapseKeys(Map<String, String> selection) {
        return LegacyScreens.synapseItems(conf, selection).stream().map(o -> {
            br.remoto.core.simulation.setup.ConductanceVO c = (br.remoto.core.simulation.setup.ConductanceVO) o;
            String type = String.valueOf(c.getCdConductanceType());
            return new SynapseCards.Key(type.substring(0, Math.max(0, type.indexOf(' '))), c.getCompartment(),
                    EditorTexts.t(LegacyScreens.compartmentGroup(c.getCompartment())));
        }).toList();
    }

    /** What a page opened with no option asked for shows (see {@link LegacyScreen#opening}). */
    public Map<String, String> opening(String screenId) {
        return screen(screenId).opening(conf);
    }

    /** What a page that asked for {@code requested} shows (see {@link LegacyScreen#shown}). */
    public Map<String, String> shown(String screenId, Map<String, String> requested) {
        return screen(screenId).shown(conf, requested);
    }

    /** The screen with the values of a refused form instead of the stored ones. */
    public ScreenView view(String screenId, Map<String, String> selection, Map<String, String> typed) {
        return screen(screenId).view(conf, selection, typed);
    }

    /** @return erros de validação; vazio quando a tela foi aplicada */
    public List<String> apply(String screenId, Map<String, String> selection, Map<String, String> form) {
        return screen(screenId).apply(conf, selection, form);
    }

    /** As {@link #apply(String, Map, Map)}, adding to {@code refused} the fields whose value was refused. */
    public List<String> apply(String screenId, Map<String, String> selection, Map<String, String> form,
                              java.util.Set<String> refused) {
        return screen(screenId).apply(conf, selection, form, refused);
    }

    public Saved save() {
        return new Saved(LegacyConfigurations.store(conf, original), conf.getTFin(), conf.getStep());
    }

    /**
     * A configuração em edição, para o {@code EditEverything} dos testes refazer a tela
     * "Miscellaneous" do original no lugar em que ela ficava e conferir que mudar as constantes de
     * tela não mudou o que se grava.
     */
    Configuration configuration() {
        return conf;
    }

    private static LegacyScreen screen(String id) {
        return LegacyScreens.find(id).orElseThrow(() -> new NoSuchElementException("tela desconhecida: " + id));
    }
}
