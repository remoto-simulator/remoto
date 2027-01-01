package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.web.i18n.Messages;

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
        nameTracts(original);
    }

    private void nameTracts(LegacyConfig config) {
        Map<String, String> names = WholeCommand.names(config);
        LegacyScreens.tracts(conf).forEach(n -> n.setTractName(names.get(n.getType())));
    }

    /**
     * This editor, with the names that the tracts have in another configuration. A save can change the name of a tract, by its
     * number of axons ({@link WholeCommand}), and a field is found again by its label.
     */
    public LegacyEditor withTractNamesOf(LegacyConfig other) {
        nameTracts(other);
        return this;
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

    /** What goes with a screen and no screen edits ({@link LegacyScreens#onlyInTheFile}), to be shown. */
    java.util.Optional<ScreenView> onlyInTheFile(String screenId) {
        return LegacyScreens.onlyInTheFile(screenId).map(s -> s.view(conf, Map.of()));
    }

    /**
     * Which synapses on a pool have cells at both ends in this scenario, item by item in the order of the
     * list of the screen Synapses - connections with all cells.
     */
    List<Boolean> synapsesInPlace(String pool) {
        java.util.Set<Object> inPlace = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        inPlace.addAll(LegacyScreens.synapseItems(conf, Map.of("pool", pool, "typePre", ReMoto.ACTIVE, "typePos",
                ReMoto.ACTIVE)));
        return LegacyScreens.synapseItems(conf, Map.of("pool", pool, "typePre", ReMoto.ALL, "typePos", ReMoto.ALL))
                .stream().map(inPlace::contains).toList();
    }

    /** As {@link #apply(String, Map, Map)}, and gives why each value was refused, by the name of its field. */
    Map<String, String> refusals(String screenId, Map<String, String> selection, Map<String, String> form) {
        return screen(screenId).refusals(conf, selection, form);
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

    /**
     * The notice of the rule of the persistent calcium current, for the page of the Motoneurons screen (issue #222); null in
     * a scenario without the constant of the neuromodulation level, which has no field for it and runs with 0.
     */
    public CalciumNotice calciumNotice(ScreenView view) {
        LegacyScreen screen = screen("motoneuron");
        String level = screen.fieldName(conf, Map.of(),
                o -> o instanceof ConfAdapters.MiscValue v && ReMoto.gammaCa.equals(v.property()), "value");
        return level == null ? null : CalciumNotice.of(view, screen.fieldName(conf, Map.of(), o -> true, "cdMotoneuronModel"),
                screen.fieldName(conf, Map.of(), o -> true, "persistentCalcium"), level);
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

    /**
     * A descending tract, as the import of spike trains offers it (issue #138).
     *
     * @param key    {@code DT:type}, as in the settings and in pyremoto
     * @param label  the name the Descending Commands screen gives it
     * @param active whether its axons reach the pools
     * @param axons  its number of axons
     * @param trains its number of imported trains, 0 when it fires its point process
     * @param spikes the spikes of those trains
     */
    public record Tract(String key, String label, boolean active, int axons, int trains, int spikes) {
    }

    /** The descending tracts of the scenario, in the order of the Descending Commands screen. */
    public List<Tract> tracts() {
        return LegacyScreens.tracts(conf).stream()
                .map(n -> new Tract(n.getCdNucleus() + ":" + n.getType(), LegacyScreens.tractLabel(n), n.isActive(),
                        n.getQuantity(), n.getSpikeTrainCount(),
                        n.hasSpikeTrains() ? new ConfAdapters.TractTrains(n).spikes() : 0))
                .toList();
    }

    /**
     * The codes of the tracts whose axons stand for the whole descending command and whose name does not say it, for the note
     * beside the name (issues #239 and #274).
     */
    public java.util.Set<String> wholeCommand() {
        return WholeCommand.noted(original);
    }

    /** Each muscle of the triceps surae has a tract of its own, with its name (issue #276). */
    public boolean oneTractForEachMuscle() {
        return WholeCommand.oneForEachMuscle(original);
    }

    /** The tracts whose axons are asked for more than a descending neuron sustains, for the screen Descending Commands (issue #230). */
    public List<TractRateNotice> tractRateNotices() {
        return LegacyScreens.tracts(conf).stream().map(n -> TractRateNotice.of(n, conf.getTFin()))
                .filter(java.util.Objects::nonNull).toList();
    }

    /**
     * What a tract asks of each of its axons, in words, for its card on the screen Descending Commands (issue #246).
     *
     * @param rate     the highest mean rate over 100 ms, by the rule of the notice ({@link TractRateNotice}), or the trains it
     *                 fires instead of its command
     * @param interval the mean ISI as a rate
     * @param above    the notice of the rate is about this tract
     */
    public record TractCommand(String rate, String interval, boolean above) {
    }

    /** The commands of the tracts with the values of this configuration, in the order of {@link #tracts}. */
    public List<TractCommand> tractCommands() {
        return LegacyScreens.tracts(conf).stream().map(n -> {
            double mean = n.getMean();
            String interval = mean <= br.remoto.core.model.signal.Modulation.T_TOLERANCE ? br.remoto.web.i18n.Messages.msg("editor.tracts.isi.none")
                    : br.remoto.web.i18n.Messages.msg("editor.tracts.isi", rounded(1000 / Math.max(TractRateNotice.MIN_INTERVAL, mean)));
            String rate = n.hasSpikeTrains() ? br.remoto.web.i18n.Messages.msg("editor.tracts.trains", n.getSpikeTrainCount())
                    : br.remoto.web.i18n.Messages.msg("editor.tracts.rate", rounded(TractRateNotice.highestRate(n, conf.getTFin())));
            return new TractCommand(rate, interval, TractRateNotice.of(n, conf.getTFin()) != null);
        }).toList();
    }

    /** A rate as a person reads it: whole from 10 spikes/s on, with one decimal place below. */
    private static Number rounded(double rate) {
        if (rate >= 10) {
            return Math.round(rate);
        }
        return Math.round(rate * 10) / 10.0;
    }

    /**
     * The spike trains of a tract, one array of times (ms) per axon, or {@code null} when it has none.
     *
     * @throws NoSuchElementException when the scenario has no such tract
     */
    public double[][] trains(String tract) {
        return tract(tract).getSpikeTrains();
    }

    /**
     * Gives a tract these spike trains, one per axon, as {@code Scenario.set_tract_trains} of
     * pyremoto does: its number of axons becomes the number of trains (issue #138). The rest of the
     * tract (its rate, its modulation, Active) stays as it was.
     *
     * @return the number of axons the tract had
     * @throws NoSuchElementException when the scenario has no such tract
     */
    public int importTrains(String tract, double[][] trains) {
        NeuronVO n = tract(tract);
        int before = n.getQuantity();
        n.setSpikeTrains(trains);
        n.setQuantity(trains.length);
        conf.setChangedConfiguration(true);
        return before;
    }

    /**
     * Takes the imported spike trains out of a tract, which goes back to the spikes of its point process (issue #275). Its number
     * of axons stays the number of trains it had.
     *
     * @return the number of trains taken out, 0 when it had none
     * @throws NoSuchElementException when the scenario has no such tract
     */
    public int removeTrains(String tract) {
        NeuronVO n = tract(tract);
        int trains = n.getSpikeTrainCount();
        if (trains > 0) {
            n.setSpikeTrains(null);
            conf.setChangedConfiguration(true);
        }
        return trains;
    }

    private NeuronVO tract(String key) {
        return LegacyScreens.tracts(conf).stream()
                .filter(n -> key != null && key.equals(n.getCdNucleus() + ":" + n.getType()))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(Messages.msg("editor.tractTrains.noTract", key)));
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
