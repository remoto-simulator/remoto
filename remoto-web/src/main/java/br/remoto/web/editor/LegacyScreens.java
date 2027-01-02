package br.remoto.web.editor;

import br.remoto.web.editor.ConfAdapters.PoolPosition;
import br.remoto.web.editor.ConfAdapters.SimulationSettings;
import br.remoto.web.editor.ConfAdapters.TractTrains;
import br.remoto.web.editor.LegacyScreen.Part;
import br.remoto.web.editor.LegacyScreen.SelectorDef;
import br.remoto.web.editor.ScreenView.Layout;
import br.remoto.web.i18n.Messages;
import br.remoto.core.model.joint.PositionTaskAnkle;
import br.remoto.core.model.neuron.Temperature;
import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.model.receptor.MileusnicSpindle;
import br.remoto.core.model.stimulus.NerveStimulation;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.Current;
import br.remoto.core.simulation.ModulatingSignal;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.ConductanceVO;
import br.remoto.core.simulation.setup.DynamicVO;
import br.remoto.core.simulation.setup.EmgCrosstalkVO;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.MuscleVO;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.setup.Nucleus;
import br.remoto.core.simulation.setup.PresynapticInhibitionVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * As telas do editor, na ordem e com os rótulos do menu do site antigo (WebContent/jsp, hoje só no repositório pai). Cada
 * tela reproduz o par JSP + Action correspondente: mesmos objetos, mesmas propriedades, mesmos
 * limites ao salvar.
 */
public final class LegacyScreens {

    /** Item do menu lateral; {@code screen == null} = tela ainda não portada. */
    public record MenuItem(String id, String title, boolean available) {
    }

    public record MenuGroup(String title, List<MenuItem> items) {
    }

    private static final Map<String, LegacyScreen> SCREENS = new LinkedHashMap<>();

    static {
        register(simulation());
        register(network());
        register(descendingCommands());
        register(synapses());
        register(motoneurons());
        register(interneurons());
        register(sensoryFibers());
        register(motorUnits());
        register(nerveStimulation());
        register(injectedCurrent());
        register(conductances());
        register(kineticProperties());
        register(synapticDynamics());
        register(proprioceptors());
        register(joint());
        register(musculotendon());
    }

    private LegacyScreens() {
    }

    public static Optional<LegacyScreen> find(String id) {
        // o fuso e o órgão de Golgi tinham uma tela cada; os links antigos abrem a que os reúne
        if ("muscleSpindle".equals(id) || "golgiTendonOrgan".equals(id)) {
            id = "proprioceptors";
        }
        // a tela Elementos biomecânicos só tinha os dois modelos, que foram para Articulação e
        // Unidades musculares (02/12/2026); os links antigos abrem a da articulação
        if ("biomechanicalElements".equals(id)) {
            id = "joint";
        }
        // Unidades musculares e Eletromiograma repetiam o núcleo, a distribuição e os MUAPs; são
        // hoje uma tela só, Músculo e EMG (03/12/2026)
        if ("emg".equals(id)) {
            id = "motorunit";
        }
        return Optional.ofNullable(SCREENS.get(id));
    }

    /**
     * Menu lateral do site antigo (template.dwt), com as telas já disponíveis marcadas. A duração
     * e o passo vêm primeiro (no original ficavam no fim): são o que mais se muda, e a duração é o
     * que decide se uma simulação cabe na memória do servidor.
     *
     * <p>Não há mais a tela "Miscellaneous", que no original ficava em Parâmetros biomecânicos e
     * juntava constantes de tudo (01/12/2026): cada uma está agora na tela do que ela regula
     * ({@link #miscPart}).
     */
    public static List<MenuGroup> menu() {
        return List.of(
                group("Simulation", "start", "Duration and Time Step"),
                // a estimulação logo depois da simulação: é o que se muda de um experimento para
                // outro; a estrutura reúne o que existe no modelo e como se liga,
                // e os parâmetros vêm depois, os neurais e em seguida os do tornozelo e do músculo,
                // onde também se escolhem os modelos de articulação e de músculo
                group("Stimulation", "stimulation", "Nerve Stimulation", "injectedCurrent", "Injected Current"),
                // Synapses - connections in the structure (request of 06/12/2026): it says what is
                // wired to what, as Descending Commands and Neural Elements say what exists
                group("Structure", "input", "Descending Commands", "network", "Neural Elements",
                        "synapse", "Synapses - connections"),
                // Proprioceptors in the parameters (request of 07/12/2026): the screen has no on/off
                // and no quantity, only the models and constants of the spindle and the tendon organ
                group("Parameters", "markov", "Synapses - kinetics", "proprioceptors", "Proprioceptors",
                        "dynamics", "Synapses - dynamics", "conductance", "Conductances",
                        "motoneuron", "Motoneurons", "interneuron", "Interneurons", "sensory", "Sensory Fibers",
                        "joint", "Joint", "motorunit", "Muscles and EMG",
                        "musculotendon", "Muscles and Tendons"));
    }

    private static MenuGroup group(String title, String... idsAndTitles) {
        List<MenuItem> items = new ArrayList<>();
        for (int i = 0; i < idsAndTitles.length; i += 2) {
            items.add(new MenuItem(idsAndTitles[i], EditorTexts.t(idsAndTitles[i + 1]),
                    SCREENS.containsKey(idsAndTitles[i])));
        }
        // em ordem alfabética no idioma da página, sem distinguir acentos nem maiúsculas
        java.text.Collator collator = java.text.Collator.getInstance(
                org.springframework.context.i18n.LocaleContextHolder.getLocale());
        collator.setStrength(java.text.Collator.PRIMARY);
        items.sort(java.util.Comparator.comparing(MenuItem::title, collator));
        return new MenuGroup(EditorTexts.t(title), items);
    }

    private static void register(LegacyScreen screen) {
        SCREENS.put(screen.id(), screen);
    }

    // ------------------------------------------------------------------ Run

    /**
     * start.jsp / StartAction ("Run → Simulation Start" no site antigo). Aqui a tela só guarda a
     * duração e o passo; quem roda é o botão "Rodar este cenário".
     */
    private static LegacyScreen simulation() {
        return new LegacyScreen("start", "Duration and Time Step",
                "How long the simulation runs, and how finely it is integrated. Every model on the other"
                        + " screens advances by this same time step, so it sets both the accuracy and the cost of a"
                        + " run.", List.of(),
                List.of(new Part(null, Layout.LIST,
                        (conf, sel) -> List.of(new SimulationSettings(conf)),
                        Object::toString,
                        List.of(Field.number("Time step", "ms", "step").clampedTo(ReMoto.minStep, null),
                                Field.number("Duration", "ms", "duration").above(0)))),
                (conf, sel, items) -> {
                    if (conf.getStep() < ReMoto.minStep) {
                        conf.setStep(ReMoto.minStep);
                    }
                },
                List.of("Time step: the integration step of every model on the other screens, and the"
                                + " interval at which the signals are stored. Smaller is more accurate and slower."
                                + " The minimum is 0.0001 ms, and a smaller value is raised to it when saved. It has"
                                + " no maximum of its own: what bounds it is the step count below.",
                        "Duration: how much time is simulated, not how long the run takes. It has to be"
                                + " greater than zero, and the duration divided by the time step cannot exceed"
                                + " 2,000,000 steps: with the default step of 0.05 ms that is 100,000 ms, and a"
                                + " smaller step lowers it in proportion. The models are detailed, and therefore"
                                + " slow: one simulated second of three public scenarios took 12 to 27 seconds with"
                                + " four threads on a laptop CPU, measured from the command line, and longer on a"
                                + " shared server."));
    }

    // ------------------------------------------------------------------ Structure

    /** network.jsp / NetworkAction. */
    /**
     * The cell types of the screen Neural Elements, in the order of its list (and of its field
     * names): pool by pool, the motoneurons and then the afferents, and the interneurons of each side.
     */
    static List<Object> networkItems(Configuration conf) {
        List<Object> list = new ArrayList<>();
        for (Nucleus nucleus : pools(conf, true, true)) {
            String cd = nucleus.getCd();
            if (cd.equals(ReMoto.IN_ext) || cd.equals(ReMoto.IN_flex)) {
                list.addAll(conf.getNeuronTypes(cd, ReMoto.IN));
            } else {
                list.addAll(conf.getNeuronTypes(cd, ReMoto.MN));
                list.addAll(conf.getNeuronTypes(cd, ReMoto.AF));
            }
        }
        return list;
    }

    private static LegacyScreen network() {
        Part neurons = new Part(null, Layout.LIST,
                (conf, sel) -> networkItems(conf),
                item -> EditorTexts.t(typeLabel(((NeuronVO) item).getType())),
                List.of(Field.bool("Active", "active"),
                        Field.integer("Quantity", null, "quantity").clampedTo(0.0, (double) ReMoto.maxNeuronsPerType)),
                new LegacyScreen.Grouping(null, item -> {
                    NeuronVO n = (NeuronVO) item;
                    return poolGroup(n.getCdNucleus(), n.getCategory());
                }, false),
                null);
        Part positions = new Part("Anatomical position of spinal neurons", Layout.LIST,
                (conf, sel) -> {
                    List<Object> list = new ArrayList<>();
                    for (String[] pool : new String[][]{{ReMoto.SOL, "SOL MN pool"}, {ReMoto.MG, "MG MN pool"},
                            {ReMoto.LG, "LG MN pool"}, {ReMoto.TA, "TA MN pool"},
                            {ReMoto.IN_ext, "Extensors IN pool (SOL, MG and LG)"},
                            {ReMoto.IN_flex, "Flexors (TA) IN pool"}}) {
                        if (PoolPosition.exists(conf, pool[0])) {
                            list.add(new PoolPosition(conf, pool[0], EditorTexts.t(pool[1])));
                        }
                    }
                    return list;
                },
                Object::toString,
                List.of(Field.number("Initial", "mm", "initial"), Field.number("Final", "mm", "final")));
        return new LegacyScreen("network", "Neural Elements",
                "Which cells exist and how many: the motoneurons of each muscle, the interneurons of each"
                        + " side and the afferent fibers, and where each pool lies along the spinal cord.", List.of(), List.of(neurons, positions),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    List<?> list = items.get(0);
                    for (Object o : list) {
                        NeuronVO n = (NeuronVO) o;
                        n.setQuantity(Math.max(0, Math.min(ReMoto.maxNeuronsPerType, n.getQuantity())));
                        // The original NetworkAction reset the stored neuron to the default on every
                        // save of this screen, so a neuron chosen on the Motoneurons or Interneurons
                        // screen was lost by saving a quantity elsewhere (interface risk 4). Only an
                        // index the new quantity no longer has goes back to the default now.
                        int[] stored = n.storedIndexes();
                        if (stored[0] > n.getQuantity()) {
                            n.setIndexStoreVm1(-1);
                        }
                        if (stored[1] > n.getQuantity()) {
                            n.setIndexStoreVm2(-1);
                        }
                    }
                    conf.setListNeuronTypes(list);
                },
                List.of("Active: a type that is not ticked, or whose quantity is zero, is not built at"
                                + " all — it costs no time and no memory, and produces no result of its own."
                                + " Unticking a type is not the same as silencing it: the cells are simply not"
                                + " there, and everything that depended on them loses that input.",
                        "The afferents are what drive the proprioceptors. The Proprioceptors screen chooses the"
                                + " models of the spindle and of the tendon organ but have no on/off and no quantity: one spindle"
                                + " and one tendon organ exist per muscle, and what they reach are the Ia and II"
                                + " fibers (spindle) and the Ib fibers (tendon organ) of that muscle, from this"
                                + " screen. With none of them active the receptor still runs and drives nothing.",
                        "Quantity: at most " + ReMoto.maxNeuronsPerType + " neurons per type.",
                        "Anatomical position: where a pool lies along the spinal cord, on the caudal-rostral"
                                + " axis, in millimetres. The axis runs caudal to rostral, so the millimetres grow"
                                + " rostrally: Initial is the caudal end of the pool and Final the rostral one."
                                + " That is the direction of the original model, where the soleus pool was laid"
                                + " out from a caudal position to a rostral one, and the lateral gastrocnemius"
                                + " (10 to 18 mm) sits rostral to the medial gastrocnemius (0 to 10 mm)."
                                + " Initial and Final are the two ends of the stretch it"
                                + " occupies, and the cells are spread evenly between them in the order of their"
                                + " index (cell i of n sits at Initial + (Final − Initial) × i/(n−1);"
                                + " in a motor nucleus the S units come first). The position only changes a result"
                                + " where distance counts: the Distance decay of the Synapses - connections screen,"
                                + " and the declining factors between Renshaw cells and motoneurons on the same"
                                + " screen."));
    }

    /**
     * O nome do trato, traduzido. O nome vem do dado ({@code ReMoto.completeName_*}), em inglês, e
     * sem passar pelo dicionário ficava em inglês na tela em português.
     */
    static String tractLabel(Object item) {
        NeuronVO n = (NeuronVO) item;
        String name = n.getTractName() == null || n.getTractName().isBlank() ? n.getType() : n.getTractName();
        return EditorTexts.t(name);
    }

    /** The descending tracts of a configuration, in the order of the Descending Commands screen. */
    static List<NeuronVO> tracts(Configuration conf) {
        List<NeuronVO> tracts = new ArrayList<>(conf.getNeuronTypes(ReMoto.DT, ReMoto.TR));
        Collections.sort(tracts);
        return tracts;
    }

    /** O ruído sináptico pelo que ele é, e não pelo código do tipo ("excitatory_MN"). */
    private static String noiseLabel(Object item) {
        String type = ((NeuronVO) item).getType();
        return EditorTexts.t(switch (type) {
            case "excitatory_MN" -> ReMoto.completeName_NoiseExcitatoryMN;
            case "inhibitory_MN" -> ReMoto.completeName_NoiseInhibitoryMN;
            default -> type;
        });
    }

    /** input.jsp / InputAction. */
    private static LegacyScreen descendingCommands() {
        String[] signals = {"none", "none", "constant", "constant", "ramp", "ramp", "random", "random",
                "sine", "sine", "square", "square", "trapezoid", "trapezoid", "triangle", "triangle", "AM", "AM",
                "series", "series"};
        Part inputs = new Part(null, Layout.LIST,
                (conf, sel) -> {
                    List list = conf.getNeuronTypes(ReMoto.DT, ReMoto.TR);
                    Collections.sort(list);
                    return list;
                },
                LegacyScreens::tractLabel,
                List.of(Field.bool("Active", "active"),
                        tractAxons(),
                        Field.choice("Distribution", "distribution", "Gm", "Gamma", "P", "Poisson", "G", "Gaussian"),
                        Field.number("ISI mean", "ms", "mean"),
                        Field.number("Std", null, "std"),
                        Field.choice("Modulation", "cdSignal", signals),
                        Field.choice("Target", "modType", "ISI", "ISI", "rate", "rate"),
                        Field.number("Start", "ms", "ini"),
                        Field.number("Stop", "ms", "fin"),
                        Field.number("Peak", null, "amp"),
                        Field.number("Frequency", "Hz", "freq"),
                        Field.number("Delay", "ms", "delay"),
                        Field.number("Width", "ms", "width"),
                        Field.number("Modulating frequency", "Hz", "modFreq"),
                        Field.number("Modulating factor", null, "modFactor")));
        Part noises = new Part("Synaptic noise", Layout.LIST,
                (conf, sel) -> conf.getNeuronTypes(ReMoto.DT, ReMoto.Noise),
                LegacyScreens::noiseLabel,
                List.of(Field.bool("Active", "active"), Field.number("ISI mean", "ms", "mean")));
        Part series = new Part("Series modulation (new in ReMoto 4)", Layout.LIST,
                (conf, sel) -> {
                    List list = conf.getNeuronTypes(ReMoto.DT, ReMoto.TR);
                    Collections.sort(list);
                    return list;
                },
                LegacyScreens::tractLabel,
                List.of(Field.text("Points: time [ms] and value", "rateSeries")));
        // after the other parts, so that their fields keep the names they had (issue #106)
        Part trains = new Part("Imported spike trains (new in ReMoto 4.6)", Layout.LIST,
                (conf, sel) -> {
                    List<TractTrains> list = new ArrayList<>();
                    for (NeuronVO tract : tracts(conf)) {
                        if (tract.hasSpikeTrains()) {
                            list.add(new TractTrains(tract));
                        }
                    }
                    return list;
                },
                item -> {
                    TractTrains t = (TractTrains) item;
                    return tractLabel(t.tract()) + ": "
                            + Messages.msg("editor.tractTrains.count", t.tract().getSpikeTrainCount(), t.spikes());
                },
                List.of(Field.choice("Trains", "trains", TractTrains.KEPT, "Kept", TractTrains.REMOVED, "Removed")));
        // the order of the gamma process over time (issue #89); last, so the fields before keep their names
        Part orderSeries = new Part("Order of the gamma process over time (new in ReMoto 4)", Layout.LIST,
                (conf, sel) -> {
                    List<NeuronVO> tracts = new ArrayList<>(conf.getNeuronTypes(ReMoto.DT, ReMoto.TR));
                    Collections.sort(tracts);
                    List<ConfAdapters.TractOrder> list = new ArrayList<>();
                    for (NeuronVO tract : tracts) {
                        list.add(new ConfAdapters.TractOrder(tract));
                    }
                    return list;
                },
                item -> tractLabel(((ConfAdapters.TractOrder) item).tract()),
                List.of(Field.text("Points: time [ms] and order", "orderSeries")));
        // the delays of the synapses of each tract drawn one by one (issue #166); last, so the fields
        // before keep their names
        Part delays = new Part("Delays of the synapses on the motoneurons (new in ReMoto 4.8)", Layout.LIST,
                (conf, sel) -> {
                    List list = conf.getNeuronTypes(ReMoto.DT, ReMoto.TR);
                    Collections.sort(list);
                    return list;
                },
                LegacyScreens::tractLabel,
                List.of(Field.number("Spread of the delays", "ms", "synapticDelaySpread")
                        .between(0.0, NeuronVO.TRACT_SYNAPTIC_DELAY_MAX)));
        return new LegacyScreen("input", "Descending Commands",
                "The descending tracts that drive the pools from above: how many axons each one has, how"
                        + " regularly they fire, and how their mean rate changes over time.", List.of(),
                List.of(inputs, noises, series, trains, orderSeries, delays),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    List<Object> modulations = new ArrayList<>();
                    for (Object o : items.get(0)) {
                        NeuronVO neu = (NeuronVO) o;
                        if (neu.isActive()) {
                            if (neu.getMean() < ReMoto.minISImean) {
                                neu.setMean(ReMoto.minISImean);
                            }
                            // a tract with trains has as many axons as trains, whatever their number
                            if (neu.getQuantity() > ReMoto.maxAxonsPerTract && !neu.hasSpikeTrains()) {
                                neu.setQuantity(ReMoto.maxAxonsPerTract);
                            }
                            ModulatingSignal signal = new ModulatingSignal();
                            signal.setAmp(neu.getAmp());
                            signal.setCdSignal(neu.getCdSignal());
                            signal.setFreq(neu.getFreq());
                            signal.setTini(neu.getIni());
                            signal.setTfin(neu.getFin());
                            signal.setWidth(neu.getWidth());
                            signal.setCdNucleus(neu.getCdNucleus());
                            signal.setCdNeuronType(neu.getType());
                            signal.setModType(neu.getModType());
                            signal.setDelay(neu.getDelay());
                            signal.setModFreq(neu.getModFreq());
                            signal.setModFactor(neu.getModFactor());
                            modulations.add(signal);
                        }
                    }
                    conf.setDescendingCommands(modulations);
                    for (Object o : items.get(1)) {
                        NeuronVO neu = (NeuronVO) o;
                        if (neu.getMean() < ReMoto.minISImean / 10) {
                            neu.setMean(ReMoto.minISImean / 10);
                        }
                    }
                    conf.setListNeuronTypes(items.get(0));
                    conf.setListNeuronTypes(items.get(1));
                },
                List.of("Only active tracts keep their modulating signal when the scenario is saved.",
                        // what the axons stand for, and how fast one can fire (issue #230)
                        "Axons: those of CM_ext and CM_flex stand for the whole descending command, that is, cortex,"
                                + " brain stem and interneurons, and not only for the axons that come straight from the"
                                + " cortex. Their number is an effective one, and not an anatomical count: in the calibrated"
                                + " profile of the ankle it was chosen for the model to reach its maximal force. With more"
                                + " axons, each one fires more slowly for the same force. At most " + ReMoto.maxAxonsPerTract + " axons per tract.",
                        // what Std, Peak and Width are, which their labels could not say (issue #72, S19)
                        "Std: with the Gaussian distribution, the standard deviation of the interval, in ms; with"
                                + " the Gamma distribution, the order of the process; the Poisson distribution does"
                                + " not use it. Peak: the height of the signal, added to the ISI mean in ms with the"
                                + " target \"ISI\", or to the rate in spikes/s with the target \"rate\".",
                        WIDTH_NOTE,
                        "Series modulation: with the modulation \"series\", the signal follows these points,"
                                + " linearly interpolated, from the first to the last; two points at the same time"
                                + " make a step. Write them as time and value separated by a space, the points"
                                + " separated by \";\" (decimal point: 0 20; 1000 40; 1000 10; 3000 10). With the"
                                + " target \"rate\", the value is added to the rate of the ISI mean, in spikes/s;"
                                + " with the ISI mean 0, it is the rate itself (any rate profile). Start, Stop and"
                                + " the other signal fields are not used.",
                        "Imported spike trains: a tract given trains made outside ReMoto (from a CSV file, under"
                                + " Spike trains from a CSV file, or by Scenario.set_tract_trains of pyremoto,"
                                + " which both write the tractSpikeTrains of the settings) fires those trains, one per"
                                + " axon, and its number of axons is the number of trains. Its"
                                + " distribution, ISI mean, Std and modulation do not reach the synapses, but they"
                                + " still set the numbers its generator draws: changing them gives another"
                                + " realization of the rest of the run, as another seed would. Taking the trains out (the"
                                + " button in the card of the tract, or Removed in All parameters) gives the tract back"
                                + " its point process, with the values it has there; after that, its axons can change.",
                        "Order of the gamma process over time: pairs of a time (ms) and an order, as \"0 10; 2000"
                                + " 1\". Each order holds from its time to the next, and the Std of the tract before the"
                                + " first; each spike is drawn with the order of the instant the tract fires, as in"
                                + " ReMoto_AIDP, whose command has order 10 in its first 2 s and 1 or 7 afterwards. It"
                                + " has no effect outside"
                                + " the gamma process. Empty: the order of the Std for the whole run.",
                        "Spread of the delays: in the original every synapse of a tract on the motoneurons has"
                                + " the delay of its type, so a spike of an axon reaches all the motoneurons it"
                                + " contacts at the same instant. With a spread, each of those synapses gets that"
                                + " delay plus a number drawn once for it, uniform from 0 to the spread, and the"
                                + " connections stay the same. The shared spikes then reach two motoneurons at"
                                + " different instants, which widens the peak of their synchrony (MODEL-NOTES.md,"
                                + " section 21.4). 0, the default, is the original."));
    }

    /**
     * The number of axons of a tract. A tract given spike trains (issue #106) has one axon per
     * train, and the engine refuses a scenario with another number, so the field refuses it too;
     * otherwise the screen would save a scenario that no longer opens.
     */
    private static Field tractAxons() {
        Field.Accessor quantity = new Field.Accessor() {
            private final Field.Accessor bean = new Field.BeanAccessor("quantity");

            @Override
            public String name() {
                return bean.name();
            }

            @Override
            public Object get(Object item) {
                return bean.get(item);
            }

            @Override
            public void set(Object item, String raw, Field.Kind kind) {
                NeuronVO tract = (NeuronVO) item;
                int axons = (Integer) Field.convert(raw, int.class, kind);
                if (tract.hasSpikeTrains() && axons != tract.getSpikeTrainCount()) {
                    throw new IllegalArgumentException(
                            Messages.msg("field.tractTrains.axons", tract.getSpikeTrainCount()));
                }
                bean.set(item, raw, kind);
            }
        };
        return new Field("Axons", null, Field.Kind.INTEGER, List.of(), List.of(quantity), null);
    }

    // ------------------------------------------------------------------ Neural Parameters

    /**
     * synapse.jsp / SynapseAction (filtros de célula de origem/alvo: "active" ou "all"). The page
     * opens both on "all" (request of 06/12/2026: with "active", the synapses of a tract or a pool
     * turned off were out of sight); the default stays "active", what an edit with no selection
     * changes, as the golden masters of the editor save it.
     */
    /**
     * The groups of neurons that may command a presynaptic inhibition (issue #92): the afferents of
     * each muscle, the descending tracts and the interneurons, as "nucleus:type", after "none".
     */
    private static String[] presynapticSources() {
        List<String> options = new ArrayList<>(List.of("", "none"));
        for (String muscle : List.of(ReMoto.SOL, ReMoto.MG, ReMoto.LG, ReMoto.TA)) {
            for (String type : List.of(ReMoto.Ia, ReMoto.II, ReMoto.Ib)) {
                options.add(muscle + ":" + type);
                options.add(muscle + ":" + type);
            }
        }
        for (String tract : List.of("CM_ext", "CM_flex", "RBE_ext", "RBE_flex", "RBI_ext", "RBI_flex")) {
            options.add(ReMoto.DT + ":" + tract);
            options.add(ReMoto.DT + ":" + tract);
        }
        for (String nucleus : List.of(ReMoto.IN_ext, ReMoto.IN_flex)) {
            for (String type : List.of(ReMoto.IaIn, ReMoto.IbIn, ReMoto.RC, ReMoto.gII)) {
                options.add(nucleus + ":" + type);
                options.add(nucleus + ":" + type);
            }
        }
        return options.toArray(new String[0]);
    }

    private static LegacyScreen synapses() {
        List<SelectorDef> selectors = List.of(
                // "Target pool" (request of 06/12/2026): the synapses listed are those that arrive at it
                new SelectorDef("pool", "Target pool", conf -> options(pools(conf, true, true)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN, ReMoto.IN), "editor.mark.cells"),
                new SelectorDef("typePre", "Incoming cell", conf -> List.of(
                        new Field.Option(ReMoto.ACTIVE, "active"), new Field.Option(ReMoto.ALL, "all")), ReMoto.ACTIVE)
                        .opensOn(ReMoto.ALL),
                new SelectorDef("typePos", "Target cell", conf -> List.of(
                        new Field.Option(ReMoto.ACTIVE, "active"), new Field.Option(ReMoto.ALL, "all")), ReMoto.ACTIVE)
                        .opensOn(ReMoto.ALL));
        Part part = new Part(null, Layout.LIST,
                // reading them used to rewrite a row of synaptic dynamics; fixed in
                // Configuration.getDynamicType, and EditorSaveTruthTest keeps it fixed
                LegacyScreens::synapseItems,
                item -> {
                    ConductanceVO c = (ConductanceVO) item;
                    return c.getPre() + " → " + c.getPos() + " (" + EditorTexts.t(c.getPolarity()) + ")";
                },
                List.of(Field.bool("Active", "active"),
                        Field.choice("Compartment", "compartment", "S", "soma", "D", "dendrite"),
                        Field.number("Maximum conductance", "nS", "gmax").between(0.0, null),
                        // No upper limit: the original site accepted more than 100 and the engine reads it as a
                        // probability of 1 (always connected); the golden master posts 100.001.
                        Field.number("Connectivity", "%", "connectivity").between(0.0, null),
                        Field.number("Transmission delay", "ms", "delay").between(0.0, null),
                        Field.number("Distance decay", "mm²", "distanceDecay").between(0.0, null)),
                new LegacyScreen.Grouping("compartment",
                        item -> compartmentGroup(((ConductanceVO) item).getCompartment())),
                List.of("Compartment"));
        Part declining = miscPart("Renshaw loop: declining factors (all pools)",
                ReMoto.decliningRCtoMN, ReMoto.decliningMNtoRC);
        // issue #92: the terminals of each type of afferent on the motoneurons of the target pool,
        // edited in place in the configuration; without a source nothing is saved
        Part presynaptic = new Part("Presynaptic inhibition of the afferent terminals (new in ReMoto 4)", Layout.LIST,
                (conf, sel) -> {
                    String pool = sel.get("pool");
                    if (conf.getNeuronTypes(pool, ReMoto.MN).isEmpty()) {
                        return List.of();
                    }
                    List<PresynapticInhibitionVO> list = new ArrayList<>();
                    for (String type : List.of(ReMoto.Ia, ReMoto.II, ReMoto.Ib)) {
                        if (((List<?>) conf.getNeuronTypes()).stream().anyMatch(o -> o instanceof NeuronVO n
                                && ReMoto.AF.equals(n.getCategory()) && type.equals(n.getType()))) {
                            list.add(conf.getPresynapticInhibition(type, pool));
                        }
                    }
                    return list;
                },
                item -> {
                    PresynapticInhibitionVO vo = (PresynapticInhibitionVO) item;
                    return vo.getAfferentType() + " \u2192 MN " + vo.getCdNucleus();
                },
                List.of(Field.choice("Source", "source", presynapticSources()),
                        Field.number("Gain", null, "gain").between(0.0, 1.0),
                        Field.number("Latency", "ms", "latency").above(0.0),
                        Field.number("Time constant", "ms", "tau").above(0.0)));
        return new LegacyScreen("synapse", "Synapses - connections",
                "Every connection of the circuit, one line per kind of synapse: how strong it is, where"
                        + " it lands on the target cell, how many of the target cells it reaches and how long it"
                        + " takes to arrive.", selectors, List.of(part, declining, presynaptic),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    conf.setSynapseTypes(new ArrayList<>(items.get(0)));
                },
                List.of("The synapses are in cards by the cell they come from, the descending tracts first, and in"
                        + " each card those on the dendrite come before those on the soma: changing the"
                        + " compartment of a synapse moves its line to the part of the new compartment when you"
                        + " save. Only motoneurons have two compartments;"
                        + " an interneuron has a single one, so its incoming synapses have no compartment to choose"
                        + " and the column is left out.",
                        "Distance decay (new in ReMoto 4): each synapse of the type gets the weight"
                        + " dec / (dec + d\u00B2), d being the distance (mm) between the two cells in the"
                        + " caudal-rostral column, and no synapse is made below 1%. 0 = no decay (weight 1)."
                        + " Motoneurons and interneurons are placed as in the original (Neural Elements: initial"
                        + " and final positions of each pool); the afferents of a muscle spread over its"
                        + " motoneuron pool, and the descending axons over the whole column. Between Renshaw"
                        + " cells and motoneurons, 0 keeps the declining factors below.",
                        "Presynaptic inhibition of the afferent terminals (new in ReMoto 4): the spikes of the source"
                        + " reduce the transmitter that the terminals of the afferents of a type release on the"
                        + " motoneurons of the target pool. Each spike arrives after the latency and the inhibition"
                        + " decays with the time constant; one spike of every neuron of the source removes the gain,"
                        + " a fraction of the release, and the inhibitions add up to the whole release at most. It"
                        + " acts on the terminals on motoneurons only, not on those on interneurons. With the source"
                        + " \"none\", the default, the terminals release as in the original. The latency (5 ms) and"
                        + " the time constant (100 ms) shown by default are starting values, not calibrated.",
                        "Declining factors of the Renshaw loop: the distance decay that the synapses from"
                        + " Renshaw cells to motoneurons and from motoneurons to Renshaw cells take when their"
                        + " Distance decay above is 0. They are the same for every pool.",
                        // issue #78: built by the engine since 4.4 (trc1), off in every public scenario
                        "Descending tracts to Renshaw cells (new in ReMoto 4.4): the six lines TR CM-IN RC, TR"
                        + " RBE-IN RC and TR RBI-IN RC, of the extensors and of the flexors, are off in every public"
                        + " scenario. Turned on, they now make the synapses they describe; up to ReMoto 4.3 the"
                        + " engine ignored them. Their values (maximum conductance, equilibrium potential,"
                        + " connectivity and delay) are those of the original table and are provisional: they have"
                        + " not been validated yet."));
    }

    /**
     * A field for the index of the neuron whose signals are stored.
     *
     * <p>The configuration keeps -1 for "the default" (the first and the middle neuron of the type),
     * and the screen shows the neuron that default resolves to. Posting that number back used to
     * turn the default into a fixed choice: saving the screen without typing anything wrote
     * {@code storedNeurons} into every scenario (interface risk 4), and the stored neuron stopped
     * following the middle of the pool when its size changed. Now a value equal to what the default
     * resolves to keeps the default.
     */
    private static Field storedIndex(String label, boolean second) {
        Field.Accessor accessor = new Field.Accessor() {
            @Override
            public String name() {
                return second ? "indexStoreVm2" : "indexStoreVm1";
            }

            @Override
            public Object get(Object item) {
                NeuronVO n = (NeuronVO) item;
                return second ? n.getIndexStoreVm2() : n.getIndexStoreVm1();
            }

            @Override
            public void set(Object item, String raw, Field.Kind kind) {
                NeuronVO n = (NeuronVO) item;
                int value = (Integer) Field.convert(raw, int.class, kind);
                int stored = n.storedIndexes()[second ? 1 : 0];
                if (stored == -1 && value == (Integer) get(item)) {
                    return; // untouched default: it stays the default
                }
                if (second) {
                    n.setIndexStoreVm2(value);
                } else {
                    n.setIndexStoreVm1(value);
                }
            }
        };
        return new Field(label, null, Field.Kind.INTEGER, List.of(), List.of(accessor), null, null, List.of(), false);
    }

    /**
     * The synapses of the screen Synapses - connections for a selection, in the order of its list
     * and of its field names ({@code ConductanceVO.compareTo}, as the original site: the soma
     * first). The page shows them in cards by origin ({@link SynapseCards}).
     */
    static List<?> synapseItems(Configuration conf, Map<String, String> sel) {
        return conf.getSynapticConductances(sel.get("pool"), sel.get("typePre"), sel.get("typePos"));
    }

    /**
     * The title of the group of a synapse on the screen Synapses - connections. The list is sorted by
     * compartment ({@code ConductanceVO.compareTo}, as on the old site), so changing the compartment
     * moves the row; with the group in sight, the row does not vanish without explanation. The cards
     * of the page ({@link SynapseCards}) title each part of a card with it.
     */
    static String compartmentGroup(String compartment) {
        if (ReMoto.somaCompartment.equals(compartment)) {
            return "Synapses on the soma";
        }
        if (ReMoto.dendriteCompartment.equals(compartment)) {
            return "Synapses on the dendrite";
        }
        return "Synapses on the single compartment";
    }

    /**
     * A família de membrana dos motoneurônios. Não estava no site antigo: a de pulso é a do
     * original e é o padrão, de modo que um cenário sem a escolha dá os resultados publicados.
     * O ganho γ da corrente de cálcio fica na mesma tela, entre as constantes de todos os núcleos.
     */
    private static Field motoneuronModel() {
        return Field.choice("Membrane model", "cdMotoneuronModel",
                ReMoto.mnModelPulse, "Pulse channels (original)",
                ReMoto.mnModelContinuous, "Continuous kinetics (persistent Na and Ca)");
    }

    /** How the calcium current of the dendrite starts and ends in the pulse membrane (issue #186). */
    private static Field persistentCalcium() {
        return Field.choice("Persistent calcium current", "persistentCalcium",
                PersistentCalcium.ORIGINAL.code(), "At the threshold of the table (original)",
                PersistentCalcium.SUSTAINED.code(), "A little below the spike, sustained (Elias et al., 2012)");
    }

    /** motoneuron.jsp / NeuronAction (task=MN). */
    private static LegacyScreen motoneurons() {
        Part membrane = confPart("Membrane (new in ReMoto 4)", List.of(motoneuronModel(),
                persistentCalcium().onlyWith(byMotoneuron(), ReMoto.mnModelPulse)
                        .because("editor.why.mn.persistentCalcium")));
        Part electrotonic = new Part("General electrotonic parameters", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.MN),
                item -> ((NeuronVO) item).getType(),
                List.of(Field.number("Dendrite specific resistance", "Ωcm²", "rmDend1", "rmDend2"),
                        // the two thresholds open the pulses of the original membrane; in the
                        // continuous one the calcium current and the action potential come from the
                        // kinetics, and a spike is the action potential itself (engine ap1)
                        Field.number("Dendrite Ca⁺⁺ channel threshold", "mV", "thresholdCa1", "thresholdCa2")
                                .onlyWith(byMotoneuron(), ReMoto.mnModelPulse).because("editor.why.mn.threshold")
                                .onlyWith(byPersistentCalcium(), PersistentCalcium.ORIGINAL.code())
                                .because("editor.why.mn.thresholdCa"),
                        Field.number("Soma threshold", "mV", "threshold1", "threshold2")
                                .onlyWith(byMotoneuron(), ReMoto.mnModelPulse).because("editor.why.mn.threshold"),
                        Field.number("Soma specific resistance", "Ωcm²", "rmSoma1", "rmSoma2"),
                        // only the continuous kinetics have a persistent sodium current (issue #79)
                        Field.number("Soma persistent sodium conductance (new in ReMoto 4)", "mS/cm²",
                                        "persistentSodium1", "persistentSodium2")
                                .onlyWith(byMotoneuron(), ReMoto.mnModelContinuous)
                                .because("editor.why.mn.persistentSodium"),
                        // only the continuous kinetics read the activation of the slow potassium (issue #90)
                        Field.number("Slow potassium activation potential (new in ReMoto 4)", "mV",
                                        "slowPotassiumActivation1", "slowPotassiumActivation2")
                                .onlyWith(byMotoneuron(), ReMoto.mnModelContinuous)
                                .because("editor.why.mn.slowPotassiumActivation"),
                        Field.number("Axon threshold", "mA", "axonThreshold1", "axonThreshold2"),
                        axonVelocity(),
                        Field.number("Membrane specific capacitance", "µF/cm²", "cm"),
                        Field.number("Cytoplasm resistivity", "Ωcm", "ri")));
        Part geometry = new Part("Geometric parameters", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.MN),
                item -> ((NeuronVO) item).getType(),
                List.of(Field.number("Soma diameter", "µm", "dsoma1", "dsoma2"),
                        Field.number("Soma length", "µm", "lsoma1", "lsoma2"),
                        Field.number("Dendrite diameter", "µm", "ddend1", "ddend2"),
                        Field.number("Dendrite length", "µm", "ldend1", "ldend2")));
        Part stored = new Part("Additional configuration", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.MN),
                item -> ((NeuronVO) item).getType(),
                List.of(storedIndex("Index of MNs that will have signals stored (1)", false),
                        storedIndex("Index of MNs that will have signals stored (2)", true)));
        // one value for the pool, typed once: the settings keep one per pool, and three fields (S, FR,
        // FF) let the last type typed overwrite the other two on reload (issue #72, S25). The field
        // reads the first type of the pool, and the save below copies it to the others.
        Part block = new Part("Conduction block (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types : List.of(types.get(0));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Blocked fraction of the pool", null, "blockedAxons").between(0.0, 1.0)));
        // one value for the pool too, read from the first type and copied to the others on saving
        Part loss = new Part("Loss of motoneurons (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types : List.of(types.get(0));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Lost fraction of the pool", null, "motoneuronLoss").between(0.0, 1.0),
                        // the fibers of the lost ones that the units that stay adopt (issue #91)
                        Field.number("Reinnervated fraction of the fibers of the lost motoneurons", null, "reinnervation")
                                .between(0.0, 1.0),
                        // how they are shared: the same factor, or eight neighbors ranked by size (issue #122)
                        Field.choice("Rule of the reinnervation", "reinnervationRule",
                                NeuronVO.REINNERVATION_UNIFORM, "The same factor in every unit",
                                NeuronVO.REINNERVATION_NEIGHBORS, "Eight neighbors, ranked by size")
                                .whenMissing(NeuronVO.REINNERVATION_UNIFORM)));
        // one value for the pool as well: the modulation of its persistent currents (issue #108)
        Part modulation = new Part("Modulation of the persistent currents (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types : List.of(types.get(0));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Factor of the persistent currents", null, "persistentModulation")
                        .between(0.0, null)));
        // one value for the pool too: the recurrent discharge of the F wave (issue #125), and before it
        // the reference of the F wave that its value reproduces (issues #139 and #256): the choice comes
        // before the number that it fills
        Part fWave = new Part("F wave (new in ReMoto 4.6)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types
                            : List.of(new ConfAdapters.FWave((NeuronVO) types.get(0), sel.get("pool")));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.choice("Reference of the probability", "recurrentReference",
                                ConfAdapters.FWave.FISHER, "Fisher (1978)",
                                ConfAdapters.FWave.LIU, "Liu et al. (2020)",
                                ConfAdapters.FWave.OTHER, "Another value").asRadios(),
                        Field.number("Probability of the recurrent discharge", null, "recurrentDischarge")
                                .between(0.0, 1.0)));
        // the spread of the two thresholds draws each motoneuron's own, which only the pulse membrane reads
        Part constants = miscPart("Refractory periods, spread of the thresholds and neuromodulation (all pools)",
                Field.number("Value", null, "value")
                        .onlyWith(byMotoneuron().forItems(LegacyScreens::thresholdSpread), ReMoto.mnModelPulse)
                        .because("editor.why.mn.thresholdSpread"),
                ReMoto.mnSomaRefractoryPeriod, ReMoto.mnAxonRefractoryPeriod,
                ReMoto.thresholdCv, ReMoto.thresholdCaCv, ReMoto.gammaCa);
        // one distribution for the pool (issue #86), read from its first type and copied to the others
        // on saving; last, so the fields before keep their names
        Part velocities = new Part("Axon velocities from a truncated Gaussian (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types : List.of(new ConfAdapters.VelocityGaussian((NeuronVO) types.get(0)));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.text("Mean, SD, minimum and maximum [m/s]", "velocityGaussian")));
        // one value for the pool as well: the fasciculations, the rate of the ectopic discharges of
        // each motoneuron and where they start (issue #129), read from the first type and copied to the
        // others on saving; after the velocities, so the fields before keep their names
        Part fasciculations = new Part("Fasciculations (new in ReMoto 4.8)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types : List.of(types.get(0));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Rate of the fasciculations of each motoneuron", "Hz", "fasciculationRate")
                                .between(0.0, NeuronVO.FASCICULATION_MAX_HZ),
                        Field.choice("Origin of the fasciculations", "fasciculationOrigin",
                                NeuronVO.FASCICULATION_DISTAL, "The terminal of the axon, in the muscle",
                                NeuronVO.FASCICULATION_PROXIMAL, "The soma end of the axon")
                                .whenMissing(NeuronVO.FASCICULATION_DISTAL)));
        // one value for the pool as well: the weight of the synapses of the tracts by the size of the
        // motoneuron (issue #159), read from the first type and copied to the others on saving; last,
        // so the fields before keep their names
        Part tractWeight = new Part("Weight of the tracts by the size of the motoneuron (new in ReMoto 4.8)", Layout.MATRIX,
                (conf, sel) -> {
                    List<?> types = conf.getNeuronTypes(sel.get("pool"), ReMoto.MN);
                    return types.isEmpty() ? types : List.of(types.get(0));
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Exponent of the weight of the tracts by size", null, "tractSizeWeight")
                        .between(0.0, NeuronVO.TRACT_SIZE_WEIGHT_MAX)));
        return new LegacyScreen("motoneuron", "Parameters of the alpha motoneurons",
                "The alpha motoneurons of a pool, type by type (S, FR and FF): the geometry and the"
                        + " passive electrical properties of the soma and of the dendrite, and the axon that carries"
                        + " the spike to the muscle. Each parameter runs from the first cell of the type to the"
                        + " last, which is what makes recruitment orderly.",
                List.of(new SelectorDef("pool", "Pool", conf -> options(pools(conf, true, false)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN), "editor.mark.mn")),
                // a escolha da membrana decide o significado de tudo o que vem depois, então abre a
                // tela; as matrizes de tipos de neurônio seguem nos índices que o handler abaixo usa
                List.of(membrane, electrotonic, geometry, stored, block, loss, modulation, fWave, constants,
                        velocities, fasciculations, tractWeight),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    if (!items.get(9).isEmpty()) {
                        double[] d = ((ConfAdapters.VelocityGaussian) items.get(9).get(0)).neuron().getVelocityDistribution();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            if (d == null) {
                                ((NeuronVO) o).clearVelocityDistribution();
                            } else {
                                ((NeuronVO) o).setVelocityDistribution(d[0], d[1], d[2], d[3]);
                            }
                        }
                    }
                    if (!items.get(4).isEmpty()) {
                        double blocked = ((NeuronVO) items.get(4).get(0)).getBlockedAxons();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            ((NeuronVO) o).setBlockedAxons(blocked);
                        }
                    }
                    if (!items.get(5).isEmpty()) {
                        double lost = ((NeuronVO) items.get(5).get(0)).getMotoneuronLoss();
                        double reinnervated = ((NeuronVO) items.get(5).get(0)).getReinnervation();
                        String rule = ((NeuronVO) items.get(5).get(0)).getReinnervationRule();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            ((NeuronVO) o).setMotoneuronLoss(lost);
                            ((NeuronVO) o).setReinnervation(reinnervated);
                            ((NeuronVO) o).setReinnervationRule(rule);
                        }
                    }
                    if (!items.get(6).isEmpty()) {
                        double factor = ((NeuronVO) items.get(6).get(0)).getPersistentModulation();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            ((NeuronVO) o).setPersistentModulation(factor);
                        }
                    }
                    if (!items.get(7).isEmpty()) {
                        double probability = ((ConfAdapters.FWave) items.get(7).get(0)).neuron().getRecurrentDischarge();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            ((NeuronVO) o).setRecurrentDischarge(probability);
                        }
                    }
                    if (!items.get(10).isEmpty()) {
                        double rate = ((NeuronVO) items.get(10).get(0)).getFasciculationRate();
                        String origin = ((NeuronVO) items.get(10).get(0)).getFasciculationOrigin();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            ((NeuronVO) o).setFasciculationRate(rate);
                            ((NeuronVO) o).setFasciculationOrigin(origin);
                        }
                    }
                    if (!items.get(11).isEmpty()) {
                        double exponent = ((NeuronVO) items.get(11).get(0)).getTractSizeWeight();
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.MN)) {
                            ((NeuronVO) o).setTractSizeWeight(exponent);
                        }
                    }
                    conf.setListNeuronTypes(items.get(1));
                    conf.setMerge(true);
                    refractoryFloor(conf, ReMoto.mnSomaRefractoryPeriod, ReMoto.mnAxonRefractoryPeriod);
                    if (conf.getMiscellaneous(ReMoto.gammaCa) < 0) {
                        conf.setMiscellaneous(ReMoto.gammaCa, 0);
                    } else if (conf.getMiscellaneous(ReMoto.gammaCa) > 1) {
                        conf.setMiscellaneous(ReMoto.gammaCa, 1);
                    }
                },
                List.of("Membrane model: the pulse channels are the ones of the original ReMoto and are the"
                                + " default, so a scenario that leaves this alone gives the published results."
                                + " The continuous kinetics replace them with a persistent sodium current and a"
                                + " calcium current; the γ gain of the calcium current is the neuromodulation level"
                                + " at the end of this screen. What is marked \"new in ReMoto 4\", here and on the"
                                + " other screens, is an addition of this version, and its default is the original"
                                + " behavior, except in the persistent calcium current.",
                        "Persistent calcium current: how the calcium current of the dendrite starts in the pulse"
                                + " channels. In the original it starts at the threshold of the table below, and above it"
                                + " the channel is inverted at every step or two, so the result depends on the integration"
                                + " step. The other choice follows Elias, Chaud and"
                                + " Kohn (2012): the threshold of each motoneuron is that of its spike less 5.2 to 4 mV,"
                                + " from the first S to the last FF unit, and the current stays on while the soma is above"
                                + " it. A new scenario starts with it (issue #222), and one saved before the choice existed"
                                + " keeps the original. It has no effect with a neuromodulation level of 0 (issue #186).",
                        "Refractory periods, spread of the thresholds and neuromodulation: one value for every"
                                + " pool. The refractory periods are at least " + ReMoto.minRefractoryPeriod
                                + " ms, and the neuromodulation level stays in [0, 1]. The properties marked with an"
                                + " asterisk are coefficients of variation, not standard deviations: the dispersion"
                                + " applied is the parameter value times the coefficient.",
                        "Axon velocities from a truncated Gaussian: four numbers in m/s, the mean, the standard"
                                + " deviation, the minimum and the maximum, as \"52 6 40 64\". The velocities of the"
                                + " pool are drawn from that distribution as the Fortran ReMoto does for demyelinating"
                                + " diseases, sorted and given by the index, the slowest to the first unit, with a seed"
                                + " of their own, so no other draw changes. Empty: the velocities of the original, linear"
                                + " along each type, from the Axon conduction velocity above. One distribution for the"
                                + " pool; the conduction block counts from the slowest axon, as before.",
                        "Columns \"from\"/\"to\": values for the first and the last motoneuron of each type.",
                        "Soma persistent sodium conductance: only the continuous kinetics have this current. By default"
                                + " it runs along the pool, from " + NeuronVO.PERSISTENT_SODIUM_FIRST + " mS/cm² at its first"
                                + " motoneuron to " + NeuronVO.PERSISTENT_SODIUM_LAST + " at its last, as in the NERLab"
                                + " parameter set of the MyoGen simulator, so the values of each type are those of where"
                                + " it starts and ends in the pool. Up to ReMoto 4.4 they were " + NeuronVO.PERSISTENT_SODIUM_FIRST
                                + " to " + NeuronVO.PERSISTENT_SODIUM_LAST + " in each type (issue #79).",
                        "Slow potassium activation potential: only the continuous kinetics read it. It is the potential,"
                                + " measured from rest, at which the opening rate of the slow potassium gate, the"
                                + " conductance behind the afterhyperpolarization, is half its maximum. The default, "
                                + NeuronVO.SLOW_POTASSIUM_ACTIVATION + " mV in every type, is the value of the MyoGen"
                                + " simulator, where the equations of that membrane come from; a lower value makes the"
                                + " conductance open at lower potentials (issue #90).",
                        "Signals stored (membrane potentials, conductances, injected current) appear in the results;"
                                + " by default, the first and the middle motoneuron of each type.",
                        "Blocked fraction of the pool: a fraction from 0 (none, as in the original) to 1 of the"
                                + " motor axons of the pool, counted from the slowest one, whose conduction is"
                                + " blocked: the spike of the soma never reaches the end-plate and the motor unit"
                                + " makes no force. It is one value for the whole pool, typed once, since it is a"
                                + " fraction of the whole pool. It is the conduction block of the Fortran version"
                                + " for demyelinating diseases (de Oliveira, Watanabe and Kohn, 2022).",
                        "Lost fraction of the pool: a fraction from 0 (none, as in the original) to 1 of the"
                                + " motoneurons of the pool, counted from the largest one down, that were lost: they"
                                + " never fire, at the soma or at the axon, so they make no force and no EMG, excite"
                                + " no Renshaw cell and do not answer the stimulus of the nerve. The ones that stay"
                                + " are the same as without the loss. It is not the conduction block, which counts"
                                + " from the slowest axon and keeps the soma firing. One value for the whole pool.",
                        "Reinnervated fraction of the fibers of the lost motoneurons: a fraction from 0 (none, as in"
                                + " the original) to 1 of the muscle fibers of the lost motoneurons that the motoneurons"
                                + " that stay adopt. Every unit that stays takes the same share, so its force and its"
                                + " MUAP grow by the same factor; with 1, the units that stay reach the maximum force of"
                                + " the whole pool. The contraction time and the duration of the MUAP do not change. It"
                                + " does nothing without a loss. One value for the whole pool.",
                        "Rule of the reinnervation: how the fibers of the lost motoneurons are shared. With the"
                                + " same factor in every unit (the default), each unit that stays takes the same share. With"
                                + " eight neighbors, ranked by size, as in the model of Sleutjes et al. (2023), the fibers"
                                + " of each lost unit go to eight units that stay, drawn at random and ranked from the"
                                + " largest to the smallest, which take 0.35, 0.35, 0.1, 0.1, 0.03, 0.03, 0.02 and 0.02 of"
                                + " them: a few units grow much and some not at all, as reported in motor neuron disease."
                                + " The fibers adopted in all are the same with both rules, and the draws come from a"
                                + " generator of their own, so no other draw changes. One value for the whole pool.",
                        "Factor of the persistent currents: scales together the persistent currents of every"
                                + " motoneuron of the pool, the gain of the calcium current of the dendrite (with the"
                                + " neuromodulation level of all the pools) and, in the continuous kinetics, the"
                                + " persistent sodium of the soma. It stands for the modulation of these currents by the"
                                + " serotonin and the noradrenaline of the brainstem, which grow after a spinal cord"
                                + " injury and with arousal. 1, the default, leaves them as in the original; 0 turns them"
                                + " off. One value for the whole pool.",
                        "Probability of the recurrent discharge: the F wave. The stimulus of the nerve that fires a"
                                + " motor axon also sends its spike up to the soma; with this probability that invasion"
                                + " sends a discharge back down the axon, 1 ms later, which reaches the muscle a second time,"
                                + " after twice the way to the spinal cord. 0, the default, is the original, where the"
                                + " invasion stops at the soma. A soma that the reflex fired before the volley arrived is"
                                + " not invaded, as its discharge collides with the volley in the axon, and gives no F wave."
                                + " Each motoneuron draws from a generator of its own, so no other draw changes. One value"
                                + " for the whole pool.",
                        "Reference of the probability: Fisher (1978) or Liu et al. (2020) writes the probability at"
                                + " which the persistence of the F wave, the share of supramaximal stimuli with an F wave, is"
                                + " that of the reference, measured in the scenario h-reflex-m-wave-published-ia: from"
                                + " 20 µV in Fisher (1978), 0.86 and 0.83 in the soleus and 0.32 and 0.33 in the tibialis"
                                + " anterior, and from 0.1 mV in Liu et al. (2020), 0.417 in the tibialis anterior. They are"
                                + " 0.023 in the soleus and 0.002 in the tibialis anterior for Fisher (1978), and 0.0085 in the"
                                + " tibialis anterior for Liu et al. (2020). The values hold for the MUAP of that scenario, that"
                                + " of the ReMoto_AIDP scenarios, and for the somas the reflex leaves to be invaded: with the"
                                + " default MUAP fewer F waves pass 20 µV, and the same probability gives a lower persistence."
                                + " Another value keeps the number typed. The reference is not stored: the screen shows the one"
                                + " whose value the probability has.",
                        "Rate of the fasciculations of each motoneuron: the spontaneous discharges of motor units at rest,"
                                + " the fasciculations of amyotrophic lateral sclerosis and of benign fasciculation. Each motoneuron"
                                + " of the pool discharges at random, a Poisson process at this mean rate, with a generator of its"
                                + " own, so no other draw changes. Every motoneuron of the pool has the same rate, so the potentials"
                                + " of the whole muscle come at the rate times the motoneurons: 0.001 Hz in the 900 of the soleus"
                                + " gives 54 a minute, about the 51.8 a minute of the gastrocnemius in ALS (Bashford and colleagues,"
                                + " 2020). 0, the default, is the original, with no fasciculation. One value for the whole pool.",
                        "Origin of the fasciculations: where the discharge starts. At the terminal of the axon, in the"
                                + " muscle (the default), where 80% or more of the fasciculations start (Roth, 1982 and 1984), it"
                                + " gives its potential at once and goes up the whole axon to the soma, which it fires unless the"
                                + " soma is refractory; on the way it meets the spikes coming down and both stop, as the spike of a"
                                + " nerve stimulus does, and with the F wave it may come back as the F response of the fasciculation."
                                + " At the soma end of the axon, where 14 to 27% of them start in ALS and 45% in benign fasciculation"
                                + " (de Carvalho and Swash, 2013), it fires the soma and goes down the axon as a spike of the soma"
                                + " does.",
                        "Exponent of the weight of the tracts by size: in the original every synapse of a descending tract"
                                + " has the same conductance whatever the size of the motoneuron, so the large units need several"
                                + " times the command of the small ones, and the drive that recruits the last FF units makes the S"
                                + " units fire at two to three times the rates of people. With an exponent k, a synapse of a tract"
                                + " on an FR or FF unit weighs (Rn of the last S unit / Rn)^k, Rn the input resistance of the"
                                + " unit, and the S units keep the weight of the original. 0, the default, is the original. The"
                                + " clone maximal-contraction-ta uses 1.75 in the tibialis anterior, chosen by the"
                                + " authors. Only the synapses of the tracts change. One value for the whole pool."));
    }

    /** interneuron.jsp / NeuronAction (task=IN). */
    private static LegacyScreen interneurons() {
        Part part = new Part("General parameters", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.IN),
                item -> ((NeuronVO) item).getType(),
                List.of(Field.number("Threshold", "mV", "threshold1", "threshold2"),
                        Field.number("Membrane specific capacitance", "μF/cm²", "cm"),
                        Field.number("Specific resistance", "Ωcm²", "rmSoma1"),
                        Field.number("Total area", "μm²", "totalArea")));
        Part stored = new Part("Additional configuration", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.IN),
                item -> ((NeuronVO) item).getType(),
                List.of(storedIndex("Index of INs that will have signals stored", false)));
        Part constants = miscPart("Refractory periods and spontaneous firing of the Renshaw cells (all pools)",
                ReMoto.inRcSomaRefractoryPeriod, ReMoto.inIaSomaRefractoryPeriod, ReMoto.inIbSomaRefractoryPeriod,
                ReMoto.gIISomaRefractoryPeriod, ReMoto.spontaneousRC_mean, ReMoto.spontaneousRC_cv);
        return new LegacyScreen("interneuron", "Parameters of the interneurons",
                "The interneurons of the spinal circuit (Renshaw cells, Ia reciprocal, Ib and group II),"
                        + " which have a single compartment each.",
                List.of(new SelectorDef("pool", "Pool", conf -> options(pools(conf, false, true)), ReMoto.IN_ext).marking((conf, sel) -> present(conf, ReMoto.IN), "editor.mark.in")),
                List.of(part, stored, constants),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    conf.setListNeuronTypes(items.get(0));
                    refractoryFloor(conf, ReMoto.inRcSomaRefractoryPeriod, ReMoto.inIaSomaRefractoryPeriod,
                            ReMoto.inIbSomaRefractoryPeriod, ReMoto.gIISomaRefractoryPeriod);
                },
                List.of(
                        "The interneuron has a single compartment: the threshold, the specific"
                                + " capacitance, the specific resistance and the total area are what set how it"
                                + " charges and when it fires. The threshold goes from the first cell of each type"
                                + " to the last, as in the motoneurons; the capacitance, the resistance and the"
                                + " area have one value per type.",
                        "The refractory period of each type and the spontaneous firing of the Renshaw cells"
                                + " are at the end of this screen, one value for every pool; the refractory periods"
                                + " are at least " + ReMoto.minRefractoryPeriod + " ms. The synapses that reach these"
                                + " cells are on the Synapses - connections screen, and how many of them exist is on Neural"
                                + " Elements.",
                        "Signals stored (membrane potentials, conductances, injected current) appear in"
                                + " the results; by default, the first interneuron of each type."));
    }

    /**
     * The velocity of the axons of a type, from the first cell to the last. The truncated Gaussian of
     * the same screen (issue #86) replaces it: NeuronFactory takes the value of the Gaussian instead.
     */
    private static Field axonVelocity() {
        return Field.number("Axon conduction velocity", "m/s", "axonVelocity1", "axonVelocity2")
                .neverReadFor(item -> ((NeuronVO) item).getVelocityDistribution() != null,
                        "editor.why.axonVelocity");
    }

    /** sensory.jsp / NeuronAction (task=AF). */
    private static LegacyScreen sensoryFibers() {
        Part part = new Part(null, Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.AF),
                item -> ((NeuronVO) item).getType(),
                List.of(Field.number("Axon threshold", "mA", "axonThreshold1", "axonThreshold2"),
                        axonVelocity()));
        Part order = new Part("Receptor-driven firing", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.AF),
                item -> ((NeuronVO) item).getType(),
                List.of(Field.integer("Gamma order", null, "gammaOrder")));
        // the loss of the largest fibers of each type, as in a neuropathy (issue #107)
        Part loss = new Part("Loss of fibers (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> conf.getNeuronTypes(sel.get("pool"), ReMoto.AF),
                item -> ((NeuronVO) item).getType(),
                List.of(Field.number("Lost fraction of the fibers", null, "afferentLoss").between(0.0, 1.0)));
        Part constants = miscPart("Refractory period of the axons (all pools)", ReMoto.afAxonRefractoryPeriod);
        // the velocities of each type drawn from a truncated Gaussian (issue #86); last, so the fields
        // before keep their names
        Part velocities = new Part("Axon velocities from a truncated Gaussian (new in ReMoto 4)", Layout.LIST,
                (conf, sel) -> {
                    List<ConfAdapters.VelocityGaussian> list = new ArrayList<>();
                    for (Object o : conf.getNeuronTypes(sel.get("pool"), ReMoto.AF)) {
                        list.add(new ConfAdapters.VelocityGaussian((NeuronVO) o));
                    }
                    return list;
                },
                item -> ((ConfAdapters.VelocityGaussian) item).neuron().getType(),
                List.of(Field.text("Mean, SD, minimum and maximum [m/s]", "velocityGaussian")));
        return new LegacyScreen("sensory", "Parameters of the sensory fibers",
                "The Ia, II and Ib afferent fibers of a muscle: the axon that carries their spikes to the"
                        + " cord, and how regular the firing driven by the receptors is.",
                List.of(new SelectorDef("pool", "Pool", conf -> options(pools(conf, true, false)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.AF), "editor.mark.af")),
                List.of(part, order, loss, constants, velocities),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    conf.setListNeuronTypes(items.get(0));
                    refractoryFloor(conf, ReMoto.afAxonRefractoryPeriod);
                },
                List.of("Receptor-driven firing: an afferent fiber does not fire on its own. Its receptor (the muscle sp"
                                + "indle for the Ia and II fibers, the Golgi tendon organ for the Ib) turns what it senses (the le"
                                + "ngth and the velocity of the muscle, or its force) into a firing rate, and the fiber turns that"
                                + " rate into spikes. This block sets how regular those spikes are; the rate itself comes from the"
                                + " models on the Proprioceptors screen.",
                        "Gamma order: the receptor (spindle or tendon organ) drives the fiber through a gamma"
                        + " process of this integer order; the higher the order, the more regular the firing"
                        + " (coefficient of variation 1/\u221Aorder at a constant rate). 0 keeps the orders of the"
                        + " original, fixed in its code: Ia 25, Ib 30 and II 400 (the II uses 25 after its first"
                        + " spike).",
                        "Lost fraction of the fibers: a fraction from 0 (none, as in the original) to 1 of the"
                        + " fibers of the type, counted from the largest down: the last of the type, which in the"
                        + " gradients of the original is the fastest and the one with the lowest threshold to the"
                        + " stimulus of the nerve. A lost fiber neither excites the cord nor answers the stimulus;"
                        + " the fibers that stay are the same as without the loss. To make the fibers slower,"
                        + " lower their axon conduction velocity, at the top of this screen.",
                        "Axon velocities from a truncated Gaussian: four numbers in m/s for each type, the mean,"
                                + " the standard deviation, the minimum and the maximum, as \"62 3 55 70\", drawn as on the"
                                + " Motoneurons screen. Empty: the velocities of the original, linear along the type.",
                        "Refractory period of the axons: one value for every pool and every type of fiber, at"
                        + " least " + ReMoto.minRefractoryPeriod + " ms. The spread of the axon thresholds and"
                        + " conduction velocities is on the Nerve Stimulation screen."));
    }

    // ------------------------------------------------------------------ Muscles and EMG

    /**
     * motorunit.jsp / MotorUnitAction e emg.jsp / EMGAction numa tela só: as duas tinham o mesmo
     * seletor de núcleo, a mesma distribuição das unidades e os mesmos fatores dos MUAPs.
     */
    private static LegacyScreen motorUnits() {
        Part model = confPart(null, List.of(muscleModel(), emgModel(), muDistribution()));
        Part muscle = new Part("Force: twitch parameters", Layout.MATRIX,
                (conf, sel) -> conf.getMotorUnitTypes(sel.get("pool")),
                item -> ((MotorUnitVO) item).getType(),
                // The peak and the time-to-peak are also the ones of the Raikova-Aladjov twitch (its
                // own are not stored, MODEL-NOTES.md, section 9); the ratio and the factor of the saturation
                // curve of that model are fixed in the code
                List.of(Field.number("Twitch peak", "N", "twitchTension1", "twitchTension2")
                                .onlyWith(byMuscle(), ReMoto.SOCDS, ReMoto.Raikova, ReMoto.Hill),
                        Field.number("Tetanus-to-twitch ratio", null, "twTet1", "twTet2")
                                .onlyWith(byMuscle(), ReMoto.SOCDS, ReMoto.Hill),
                        Field.number("Saturation factor", null, "b1", "b2")
                                .onlyWith(byMuscle(), ReMoto.SOCDS, ReMoto.Hill),
                        Field.number("Twitch time-to-peak", "ms", "contractionTime1", "contractionTime2")
                                .onlyWith(byMuscle(), ReMoto.SOCDS, ReMoto.Raikova, ReMoto.Hill)));
        Part muap = new Part("Action potential: MUAP parameters", Layout.MATRIX,
                (conf, sel) -> conf.getMotorUnitTypes(sel.get("pool")),
                item -> ((MotorUnitVO) item).getType(),
                List.of(Field.number("MUAP scale factor (A MUAP)", "mV", "ampEMG1", "ampEMG2"),
                        Field.number("MUAP duration factor (λ MUAP)", "ms", "lambdaEMG1", "lambdaEMG2")));
        Part volume = miscPart("Muscles, skin and noise (all muscles)",
                ReMoto.thickness + ReMoto.SOL, ReMoto.thickness + ReMoto.MG, ReMoto.thickness + ReMoto.LG,
                ReMoto.thickness + ReMoto.TA, ReMoto.skinLayer, ReMoto.tauAttenuation, ReMoto.cteEnlargement,
                ReMoto.noiseEMG);
        // one value for the muscle (issue #87): the field reads its first type and the save copies it
        // to the others. Last, so the field names of the parts before it stay as they were
        Part muapModel = new Part("Curves of the MUAP (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> firstOf(conf.getMotorUnitTypes(sel.get("pool"))),
                item -> EditorTexts.t("Value"),
                List.of(Field.choice("Version of the curves", "muapModel",
                                MotorUnitVO.MUAP_REMOTO, "Of the original",
                                MotorUnitVO.MUAP_FORTRAN, "Of the Fortran ReMoto, drawn for each unit")
                        .whenMissing(MotorUnitVO.MUAP_REMOTO),
                        // issue #158: last in the part, so the name of the field before it stays as it was
                        Field.number("Share of the first-order curve", null, "muapFirstOrderFraction")
                                .between(0.0, 1.0).byDefault(0.5)));
        // one value for each type (issue #105): the fatigability of its units. Last, so the field
        // names of the parts before it stay as they were
        Part fatigue = new Part("Fatigue (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> conf.getMotorUnitTypes(sel.get("pool")),
                item -> ((MotorUnitVO) item).getType(),
                List.of(Field.number("Fatigability", "1/s", "fatigability")
                        .between(0.0, null)
                        .onlyWith(byMuscle(), ReMoto.SOCDS, ReMoto.Raikova, ReMoto.Hill)));
        // issue #111: what the electrode over the chosen muscle picks up from each other muscle, edited
        // in place in the configuration; a fraction of 0 is not saved. Last, so the field names of the
        // parts before it stay as they were
        Part crosstalk = new Part("Crosstalk at the electrode (new in ReMoto 4.8)", Layout.LIST,
                (conf, sel) -> crosstalkItems(conf, sel.get("pool")),
                item -> {
                    EmgCrosstalkVO vo = (EmgCrosstalkVO) item;
                    return EditorTexts.t("EMG of") + " " + vo.getSource();
                },
                List.of(Field.number("Fraction at the electrode", null, "fraction").between(0.0, 1.0)));
        return new LegacyScreen("motorunit", "Muscles and EMG",
                "What a motoneuron spike produces in the muscle: a twitch, which sums into the force, and"
                        + " an action potential, which sums into the electromyogram.",
                List.of(new SelectorDef("pool", "Muscle", conf -> options(pools(conf, true, false)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN), "editor.mark.mn")),
                List.of(model, muscle, muap, volume, muapModel, fatigue, crosstalk),
                (conf, sel, items) -> {
                    if (!items.get(4).isEmpty()) {
                        String chosen = ((MotorUnitVO) items.get(4).get(0)).getMuapModel();
                        Double firstOrder = ((MotorUnitVO) items.get(4).get(0)).getMuapFirstOrderFraction();
                        for (Object o : items.get(1)) {
                            ((MotorUnitVO) o).setMuapModel(chosen);
                            ((MotorUnitVO) o).setMuapFirstOrderFraction(firstOrder);
                        }
                    }
                    for (Object f : items.get(5)) {
                        for (Object o : items.get(1)) {
                            if (((MotorUnitVO) o).getType().equals(((MotorUnitVO) f).getType())) {
                                ((MotorUnitVO) o).setFatigability(((MotorUnitVO) f).getFatigability());
                            }
                        }
                    }
                    conf.setListMotorUnitTypes(items.get(1));
                    conf.setEMGParameters(items.get(2));
                },
                List.of(
                        "Twitch peak, tetanus-to-twitch ratio and saturation factor: the force of a single"
                                + " twitch of one unit of that type, how many times its fully fused contraction"
                                + " exceeds that twitch, and the factor of the saturation curve between the two."
                                + " With the twitch time-to-peak, they are what grade the force of the pool as more"
                                + " units are recruited and fire faster, and their product over the units is the"
                                + " maximum force of the nucleus.",
                        "The tetanic force column of the stored table is not on this screen: it is kept in the"
                                + " scenario as it is, but no force computation reads it. The force scale comes from"
                                + " the twitch peak and the tetanus-to-twitch ratio above.",
                        "The ratio and the saturation factor were fixed in the code of the original and are now"
                                + " saved with the scenario; leaving them as they are keeps the original results.",
                        "MUAP scale and duration factors: the amplitude and the width of the action"
                                + " potential that a unit of that type adds to the electromyogram, with the shape of"
                                + " the MUAP model above.",
                        "Muscles, skin and noise: the thickness of each muscle and of the skin, how fast the"
                                + " amplitude of a MUAP falls and its duration widens with the depth of its unit, and"
                                + " the noise added to the signal, as a fraction of it. One value for every muscle,"
                                + " whichever is chosen above.",
                        "Curves of the MUAP: those of the original, or those of the Fortran ReMoto, whose"
                                + " Hermite-Rodriguez curves are not normalized to the peak (about 0.51 and 0.69 of the"
                                + " scale factor, against 1), are drawn for each unit and get 5% of dispersion in"
                                + " amplitude and duration."
                                + " Its draws come from a generator of their own, so it changes the EMG and no spike"
                                + " or force. One value for the muscle.",
                        "Share of the first-order curve: the fraction of the units whose MUAP has the"
                                + " first-order curve of Hermite-Rodriguez, of two phases, and not the second-order"
                                + " one, of three. The original gives each curve to half of the units, with no source"
                                + " for the share; in the surface MUAPs of people the first-order curve fits most of"
                                + " them better (MODEL-NOTES.md, section 21.3). With the curves of the original, the"
                                + " units that have it are spread evenly along the pool; with those of the Fortran,"
                                + " each unit draws it. 0.5, the default, is the original. With more of the first"
                                + " order the EMG has a lower median frequency, so the duration factors of the MUAPs"
                                + " were chosen with one half. It changes the EMG and no spike or force. One value for"
                                + " the muscle.",
                        "Fatigability: the fatigue of the units of that type, which the original did not have. A"
                                + " unit loses this fraction of its force for each second of full activation, its"
                                + " twitch slowing as the force falls, and does not recover, as in the model of Potvin"
                                + " and Fuglevand (2017). 0, the default, is the original, where the units never tire."
                                + " The scenario Fatigue of the medial gastrocnemius under stimulation has the values"
                                + " calibrated against the units of the cat measured by Burke et al. (1973): 0.000065"
                                + " for S, 0.00169 for FR and 0.0186 for FF. With the Raikova-Aladjov model only the"
                                + " force falls, and the Distributed-Moments Model does not read it.",
                        "Crosstalk at the electrode: the fraction of the EMG of each other muscle that the electrode"
                                + " over the chosen muscle picks up, as the surface EMG of the soleus picks up part of that"
                                + " of the gastrocnemii. The fraction is of the signal of the other muscle: 0.05 adds 5% of"
                                + " its EMG. The run then also gives the EMG at that electrode, its own EMG plus these"
                                + " fractions of the others, raw and with the noise and the filter of the EMG of the muscle;"
                                + " the EMG of each muscle stays its own. The fraction is the same at every frequency and for"
                                + " every unit: the change of the shape of the potentials on their way to the electrode is"
                                + " left out. 0, the default, is the original, with no electrode output. The values measured"
                                + " in people are in section 32 of the model notes.",
                        "Which muscles take part is set in Structure → Neural Elements.",
                        // it computes no force, which nothing said (issue #72, S23)
                        "Distributed-Moments Model: kept from the original, it computes the activation of the"
                                + " units but never computed force; with it the force of the muscle stays at 0."
                                + " Choose another muscle model to see force.",
                        SETTINGS_NOTE));
    }

    /**
     * The crosstalk onto the electrode over the muscle, one row for each other muscle with motor units
     * (issue #111), in the order of the muscles; none when the muscle itself has no motor units.
     */
    private static List<EmgCrosstalkVO> crosstalkItems(Configuration conf, String electrode) {
        Set<String> muscles = new java.util.HashSet<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu) {
                    muscles.add(mu.getCdNucleus());
                }
            }
        }
        List<EmgCrosstalkVO> list = new ArrayList<>();
        if (!muscles.contains(electrode)) {
            return list;
        }
        for (String source : List.of(ReMoto.SOL, ReMoto.MG, ReMoto.LG, ReMoto.TA)) {
            if (!source.equals(electrode) && muscles.contains(source)) {
                list.add(conf.getEmgCrosstalk(source, electrode));
            }
        }
        return list;
    }

    // ------------------------------------------------------------------ campos ligados à Configuration

    /** Escolhas de biomechanicalElements.jsp, agora nas telas Articulação e Unidades musculares (valores lidos pela JointFactory). */
    static Field muscleModel() {
        return Field.choice("Muscle model", "cdMuscleModel",
                ReMoto.SOCDS, "Second-order critically-damped system", ReMoto.Raikova, "Raikova-Aladjov Model",
                ReMoto.Hill, "Hill-type Model", ReMoto.DistributionMoments, "Distributed-Moments Model (no force)");
    }

    static Field spindleModel() {
        return Field.choice("Model", "cdSpindleModel",
                ReMoto.spindleModelMileusnic, "Mileusnic", ReMoto.spindleModelProchazka, "Prochazka");
    }

    /** The mass of the intrafusal fibers of the Mileusnic spindle (issue #154). */
    static Field spindleMass() {
        return Field.choice("Mass of the intrafusal fibers", "spindleMass",
                MileusnicSpindle.Mass.ORIGINAL.code(), "That of the source (original)",
                MileusnicSpindle.Mass.NONE.code(), "No mass");
    }

    /** What the chain fiber of the Mileusnic spindle gives to the afferents (issue #197). */
    static Field spindleChain() {
        return Field.choice("Chain fiber", "spindleChain",
                MileusnicSpindle.Chain.ORIGINAL.code(), "Gives nothing to the afferents (original)",
                MileusnicSpindle.Chain.SOURCE.code(), "With the gains of bag 2 (Mileusnic et al., 2006)");
    }

    /** How many steps each pulse of a train lasts (issue #156). */
    static Field pulseSteps() {
        return Field.choice("Steps of each pulse", "pulseSteps",
                NerveStimulation.PulseSteps.ORIGINAL.code(), "By the time from its start (original)",
                NerveStimulation.PulseSteps.FIRST.code(), "As many as the first pulse",
                NerveStimulation.PulseSteps.WIDTH.code(), "Pulse width / time step");
    }

    static Field axonThreshold() {
        return Field.choice("Axon threshold", "thresholdModel",
                NerveVO.CURRENT_THRESHOLD, "By current (original)",
                NerveVO.CHARGE_THRESHOLD, "By charge, with leak",
                NerveVO.NODE_THRESHOLD, "Node of Ranvier");
    }

    // The model choices that fields depend on (Field.onlyWith). Methods, and not constants: the
    // screens are registered before the static fields of this class are initialized.

    /** The muscle model: the twitch of each model, and the mechanics of the Hill muscle. */
    /** The activation of the Hill muscle, kept in each type of the muscle (issue #88). */
    static Field hillActivation() {
        return Field.choice("Activation", "hillActivation",
                        MotorUnitVO.HILL_SOCDS, "Second-order twitch (original)",
                        MotorUnitVO.HILL_RAIKOVA, "Raikova-Aladjov twitch (ReMoto_AIDP)")
                .whenMissing(MotorUnitVO.HILL_SOCDS);
    }

    /** The activation of the Hill muscle, read on the motor unit type of the row. */
    static ModelChoice byHillActivation() {
        return ModelChoice.ofItem(hillActivation());
    }

    static ModelChoice byMuscle() {
        return ModelChoice.ofScenario(muscleModel());
    }

    /** The membrane of the motoneurons: the thresholds that open the pulses of the original one. */
    static ModelChoice byMotoneuron() {
        return ModelChoice.ofScenario(motoneuronModel());
    }

    /** The persistent calcium of the pulse membrane: the threshold of the table and the pulse of the original. */
    static ModelChoice byPersistentCalcium() {
        return ModelChoice.ofScenario(persistentCalcium());
    }

    /** The joint model: the load of the position task, the imposed angle. */
    static ModelChoice byJoint() {
        return ModelChoice.ofScenario(jointModel());
    }

    /** The spindle model: the fusimotor drive and the gains of the Mileusnic spindle. */
    static ModelChoice bySpindle() {
        return ModelChoice.ofScenario(spindleModel());
    }

    /** How the axons of a nerve decide to fire, nerve by nerve: the time constants of the charge. */
    static ModelChoice byAxonThreshold() {
        return ModelChoice.ofItem(axonThreshold());
    }

    static Field emgModel() {
        return Field.choice("MUAP model", "cdEMGModel", ReMoto.emgModelHermiteRodriguez, "Hermite-Rodriguez");
    }

    static Field jointModel() {
        return Field.choice("Joint model", "cdJointModel",
                "isometric", "Isometric", "pendulum", "Inverted Pendulum", "position", "Position Task",
                ReMoto.imposedAngle, "Imposed angle (perturbation)");
    }

    static Field muDistribution() {
        return Field.choice("Motor unit distribution in a muscle section",
                "muDistribution", "1", "preset", "2", "random", "3", "linear");
    }

    private static final String SETTINGS_NOTE = "Model choices, gains and angles are saved with the scenario.";

    /** What the Width of a signal is, on the screens whose signals have no stochastic shape (issue #72, S19). */
    private static final String WIDTH_NOTE = "Width: each pulse of the square signal, the rise of the ramp, and each"
            + " segment of the triangle and of the trapezoid, in ms.";

    /** The first item of a list, alone, or nothing: the one value of a pool kept in each of its types. */
    private static List<?> firstOf(List<?> types) {
        return types == null || types.isEmpty() ? List.of() : List.of(types.get(0));
    }

    /** Uma "linha" só: a própria Configuration, como os formulários que usavam conf.get/set direto. */
    private static Part confPart(String title, List<Field> fields) {
        return new Part(title, Layout.MATRIX, (conf, sel) -> List.of(conf),
                item -> EditorTexts.t("Value"), fields, null, null, true);
    }

    /**
     * Constantes da tabela MISCELLANEOUS na tela do que elas regulam, uma linha por constante.
     * No site antigo (miscellaneous.jsp) eram todas uma lista só, na tela "Miscellaneous" de
     * Parâmetros biomecânicos: períodos refratários, ruído do EMG, declínio das sinapses de
     * Renshaw. Valem para todos os núcleos, e o título da parte diz isso, porque as telas que as
     * recebem escolhem um núcleo. O passo e as posições dos núcleos, que estavam lá repetidos, ficam
     * só em Duração e passo e em Elementos neurais.
     */
    private static Part miscPart(String title, String... properties) {
        return miscPart(title, Field.number("Value", null, "value"), properties);
    }

    /** The same, with the field of the value declared by the screen (a dependency on a model choice). */
    private static Part miscPart(String title, Field value, String... properties) {
        return new Part(title, Layout.LIST,
                (conf, sel) -> {
                    List<Object> list = new ArrayList<>();
                    for (String p : properties) {
                        ConfAdapters.MiscValue.of(conf, p).ifPresent(list::add);
                    }
                    return list;
                },
                Object::toString,
                List.of(value));
    }

    /** A constant that spreads the thresholds of the motoneurons around the value of each type. */
    private static boolean thresholdSpread(Object item) {
        return item instanceof ConfAdapters.MiscValue v
                && (ReMoto.thresholdCv.equals(v.property()) || ReMoto.thresholdCaCv.equals(v.property()));
    }

    /** A voltage-dependent channel of a motoneuron (gNaM-S, gKQ-FF), and not of an interneuron. */
    private static boolean motoneuronChannel(Object item) {
        if (!(item instanceof ConductanceVO c) || c.getCdConductanceType() == null) {
            return false;
        }
        String type = c.getCdConductanceType().substring(c.getCdConductanceType().indexOf('-') + 1);
        return ReMoto.S.equals(type) || ReMoto.FR.equals(type) || ReMoto.FF.equals(type);
    }

    /** The slow potassium of a motoneuron, whose equilibrium potential only the pulse membrane reads. */
    /**
     * The row of the sodium inactivation (gNaH) of any neuron: the pulse sodium of the engine takes the
     * maximum conductance, the equilibrium potential and the time-to-peak from the activation (gNaM),
     * and only alpha and beta from this row; the continuous membrane reads none of it.
     */
    private static boolean sodiumInactivation(Object item) {
        return item instanceof ConductanceVO c && c.getCdConductanceType() != null
                && c.getCdConductanceType().startsWith(ReMoto.gNaH + "-");
    }

    private static boolean motoneuronSlowPotassium(Object item) {
        return motoneuronChannel(item) && ((ConductanceVO) item).getCdConductanceType().startsWith(ReMoto.gKQ + "-");
    }

    /** The calcium of the dendrite of a motoneuron, whose pulse only the current of the original has. */
    private static boolean motoneuronCalcium(Object item) {
        return motoneuronChannel(item) && ((ConductanceVO) item).getCdConductanceType().startsWith(ReMoto.gCaP + "-");
    }

    /** O piso dos períodos refratários, que a tela "Miscellaneous" do original aplicava ao salvar. */
    private static void refractoryFloor(Configuration conf, String... properties) {
        for (String p : properties) {
            if (conf.getMiscellaneous(p) < ReMoto.minRefractoryPeriod) {
                conf.setMiscellaneous(p, ReMoto.minRefractoryPeriod);
            }
        }
    }

    // ------------------------------------------------------------------ Stimulation

    /**
     * O nervo por extenso e os músculos dele. A sigla sozinha (CPN, PTN) não dizia qual nervo era
     * nem o que ele excita; quem decide isso no modelo é o {@code StimulationFactory}: o CPN chega
     * aos axônios motores e sensoriais do tibial anterior, o PTN aos do sóleo e dos gastrocnêmios.
     */
    private static String nerveLabel(Object item) {
        String nerve = ((NerveVO) item).getCdNerve();
        return switch (nerve) {
            case ReMoto.CPN -> EditorTexts.t("CPN: common peroneal nerve (supplies the tibialis anterior)");
            case ReMoto.PTN -> EditorTexts.t("PTN: posterior tibial nerve (supplies the soleus and the gastrocnemii)");
            default -> nerve;
        };
    }

    /** The shape of the signal that modulates the frequency of the train of a nerve. */
    private static Field nerveModulation() {
        return Field.choice("Modulation", "cdSignal", "none", "none", "constant", "constant", "ramp", "ramp",
                "sine", "sine", "square", "square", "random", "random", "trapezoid", "trapezoid",
                "triangle", "triangle", "stochastic", "stochastic");
    }

    /** stimulation.jsp / StimulationAction. */
    private static LegacyScreen nerveStimulation() {
        // The distances count from the electrode, on the skin over the nerve: the title says where
        // that point is, the figure above draws both stretches, and each column says where it ends.
        // On the screen the pulse comes first (start, stop, intensity...), which is what a reader
        // changes, and the two distances last; the form keeps the order of the original Action
        // (issue #56: at 1280 px the pulse was out of view, behind the two long distance headers).
        Part part = new Part("Stimulation electrode placed on the skin, just over the nerve", Layout.LIST,
                (conf, sel) -> conf.getNerves(),
                LegacyScreens::nerveLabel,
                // no negative distance, intensity, frequency or width: a negative distance gave a
                // response before the stimulus, with no word from the editor (issue #72, S16). Zero
                // stays allowed: public scenarios store 0 for a nerve they do not use
                List.of(Field.bool("Active", "active"),
                        Field.number("Distance to the spinal entry", "m", "stimulusSpinalEntry").between(0.0, null),
                        Field.number("Distance to the end plate", "m", "stimulusEndPlate").between(0.0, null),
                        Field.number("Start", "ms", "tini"),
                        Field.number("Stop", "ms", "tfin"),
                        Field.number("Intensity", "mA", "amp").between(0.0, null),
                        Field.number("Frequency", "Hz", "freq").between(0.0, null),
                        nerveModulation(),
                        Field.number("Width", null, "width").between(0.0, null)))
                .showingFirst("Active", "Start", "Stop", "Intensity", "Frequency", "Modulation", "Width");
        Part order = confPart(null, List.of(Field.choice("Motor-unit recruitment order", "recruitmentOrderFES",
                "linear", "Linear")));
        // aqui basta a sigla: o nome por extenso já está na tabela de cima, e repeti-lo empurrava
        // as colunas para fora da tela
        Part pulse = new Part("Pulse and axon threshold (new in ReMoto 4)", Layout.LIST,
                (conf, sel) -> conf.getNerves(),
                item -> ((NerveVO) item).getCdNerve(),
                // by current, an axon fires when the intensity passes its threshold, whatever the width
                List.of(Field.number("Pulse width", "ms", "pulseWidth")
                                .onlyWith(byAxonThreshold(), NerveVO.CHARGE_THRESHOLD, NerveVO.NODE_THRESHOLD),
                        axonThreshold(),
                        Field.number("Time constant, motor axons", "ms", "tauMotor")
                                .onlyWith(byAxonThreshold(), NerveVO.CHARGE_THRESHOLD),
                        Field.number("Time constant, sensory axons", "ms", "tauSensory")
                                .onlyWith(byAxonThreshold(), NerveVO.CHARGE_THRESHOLD),
                        pulseSteps().onlyWith(byAxonThreshold(), NerveVO.CHARGE_THRESHOLD, NerveVO.NODE_THRESHOLD),
                        // under any threshold: the stimulus is what each axon meets (issue #127)
                        Field.number("Threshold fluctuation", null, "thresholdFluctuation").between(0.0, 0.99),
                        // no value: the node at 36 °C, as before (issue #124), which the field shows (#140)
                        Field.number("Temperature of the nodes", "°C", "nodeTemperature")
                                .between(Temperature.MIN, Temperature.MAX)
                                .byDefault(Temperature.REFERENCE_NODE)
                                .onlyWith(byAxonThreshold(), NerveVO.NODE_THRESHOLD)));
        Part spread = miscPart("Spread of the axons, motor and sensory (all nerves)",
                ReMoto.axonThresholdCv, ReMoto.axonVelocityCv);
        // The limb of the person (issue #124): the temperature of the skin, kept, and a factor for the
        // distances above, applied once on saving. Last, so the field names of the parts before it
        // stay as they were.
        Part limb = new Part("The limb: skin temperature and size (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> List.of(new ConfAdapters.Limb(conf)),
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Skin temperature", "°C", "skinTemperature")
                                .between(Temperature.MIN, Temperature.MAX)
                                .byDefault(Temperature.REFERENCE_SKIN),
                        // the subject of the scenario is declared 1.70 m tall (issue #140), as the
                        // reference of Scenario.scale_nerves of pyremoto
                        Field.number("Size of the person relative to the subject of the scenario (1.70 m)", null,
                                "distanceScale").above(0).byDefault(1.0)));
        return new LegacyScreen("stimulation", "Nerve Stimulation",
                "Electrical pulses on the tibial and the common peroneal nerves, which is how M waves and"
                        + " H reflexes are produced: where the stimulus sits along the nerve, how strong it is, and"
                        + " how each axon decides to fire.", List.of(), List.of(order, part, pulse, spread, limb),
                (conf, sel, items) -> {
                    Double scale = ((ConfAdapters.Limb) items.get(4).get(0)).getDistanceScale();
                    for (Object o : items.get(1)) {
                        NerveVO nerve = (NerveVO) o;
                        if (scale != null) {
                            nerve.setStimulusSpinalEntry(nerve.getStimulusSpinalEntry() * scale);
                            nerve.setStimulusEndPlate(nerve.getStimulusEndPlate() * scale);
                        }
                        // only the node of Ranvier has a temperature, and the engine refuses one
                        // under another threshold: it is not kept, and the save message says so
                        if (nerve.getNodeTemperature() != null
                                && !NerveVO.NODE_THRESHOLD.equals(nerve.getThresholdModel())) {
                            nerve.setNodeTemperature(null);
                        }
                        // an inactive nerve sends no pulse, and its stop time must not lengthen the run
                        if (nerve.isActive() && nerve.getTfin() > conf.getTFin()) {
                            conf.setTFin(nerve.getTfin());
                        }
                    }
                    conf.setNerves(new ArrayList<>(items.get(1)));
                },
                List.of("A stop time of an active nerve after the end of the simulation extends its duration;"
                                + " that of an inactive nerve does not. The message after saving says so.",
                        "Width: the rise of the ramp and each segment of the triangle and of the trapezoid, in ms;"
                                + " with the stochastic modulation, the order of the gamma draw, without unit. It is"
                                + " not the pulse width of the section below.",
                        "Spread of the axons: the coefficients of variation (marked with an asterisk) of the"
                                + " threshold and of the conduction velocity of every axon, motor and sensory, around"
                                + " the values of the Motoneurons and Sensory Fibers screens. The velocity has no"
                                + " spread in any public scenario until it is set here.",
                        "Pulse width: 1 ms in the original. Axon threshold by current (the original): an axon fires"
                                + " when the intensity passes its threshold, whatever the pulse width. By charge, with"
                                + " leak: each axon integrates the stimulus with the time constant of its kind (motor"
                                + " or sensory) and fires when the charge passes the threshold, giving the"
                                + " strength-duration curve: short pulses need more current, long pulses favor the"
                                + " axons with the longer time constant (the sensory ones, hence the H reflex). The"
                                + " thresholds of the axons keep their meaning: the current of a 1 ms pulse."
                                + " Chronaxie = time constant \u00D7 ln 2.",
                        "Steps of each pulse: in the original, a pulse lasts while the time is within its width of"
                                + " its start, both ends included. One that starts on a time step lasts a step more"
                                + " than one that starts between two (21 and 20 steps of 0.05 ms, for 1 ms), so when"
                                + " the period is not a whole number of steps, as at 0.3 or 60 Hz, the first pulse of"
                                + " the train carries more charge than the others. With the other two choices every"
                                + " pulse lasts the same: the steps of the first pulse, or the pulse width divided by"
                                + " the time step.",
                        "Threshold fluctuation: the coefficient of variation of the threshold of each axon from"
                                + " one stimulus to the next, in fractions of the threshold. In the original (0) an axon"
                                + " keeps one threshold for the whole run, and the same stimulus always fires the same"
                                + " axons. Above 0, each axon draws a new threshold at each pulse, around its own, so a"
                                + " stimulus near it fires the axon at some times and not at others, and the units of the M"
                                + " wave alternate. In nine human motor axons it was 0.0165 \u00B1 0.0026 (Hales et al., 2004, J"
                                + " Physiol 559:953).",
                        "Node of Ranvier: each axon has, at the stimulus site, a node and its internode with the"
                                + " channels of the human axon model of Bostock (transient and persistent Na\u207A,"
                                + " fast and slow K\u207A, h current, leak and Na\u207A/K\u207A pump), with the"
                                + " motor and sensory parameters of Howells et al. (2012, J Physiol 590:1625). The"
                                + " strength-duration curve, refractoriness, supernormality and accommodation come"
                                + " from the model; the time constants above are not used. The thresholds of the axons"
                                + " keep their meaning (the current of a 1 ms pulse), and the conduction from the"
                                + " stimulus site is still a delay. Spikes that come from the soma or the receptor"
                                + " do not pass through the node model.",
                        "Temperature of the nodes: the temperature of the axons at the stimulus site, which only"
                                + " the node of Ranvier reads. Its channels are those of 36 \u00B0C, and another"
                                + " temperature changes their rates and conductances by their Q10 (Howells et al., 2013),"
                                + " so the same stimulus finds another threshold. 36 \u00B0C, the value shown when the"
                                + " scenario has none, is that of the original, and saving it keeps no value. From 15"
                                + " to 45 \u00B0C. Under another axon threshold it is not kept, and the message after"
                                + " saving says so.",
                        "Skin temperature: the conduction velocity of every motor axon changes by 1.1 m/s, and that"
                                + " of every afferent by 1.7 m/s, per degree from 32 \u00B0C, the skin temperature at"
                                + " which the velocities of the tables are taken (Halar et al., 1980); the latencies"
                                + " follow, and the subject is the same. 32 \u00B0C, the value shown when the scenario"
                                + " has none, gives the velocities of the tables, as before, and saving it keeps no"
                                + " value. From 15 to 45 \u00B0C. Cooling a limb is setting both temperatures: in the"
                                + " model the velocity of an axon does not follow its node.",
                        "Size of the person relative to the subject of the scenario: the height of the person over"
                                + " that of the subject, which ReMoto declares 1.70 m tall. That height is a convention"
                                + " of ReMoto 4: the thesis that gives the distances of the nerves (Cisi, 2007) does not"
                                + " state it. For a person of 1.80 m, 1.80/1.70 = 1.06; the length of the leg of one over"
                                + " that of the other also serves. On saving, both distances of every nerve are"
                                + " multiplied by it, and the message after saving gives the new ones; the field shows"
                                + " 1.0 again, and the distances keep the result. Distances measured in the exam can be"
                                + " typed in the table instead."));
    }

    /** injectedCurrent.jsp / InjectedCurrentAction. */
    private static LegacyScreen injectedCurrent() {
        Part part = new Part(null, Layout.LIST,
                (conf, sel) -> conf.getInjectedCurrents(sel.get("pool")),
                item -> ((Current) item).getCdNeuronType(),
                List.of(Field.bool("Active", "active"),
                        Field.choice("Neuron compartment", "compartment", "S", "soma", "D", "dendrite"),
                        Field.number("Amplitude", "nA", "imax"),
                        // Quase toda corrente injetada da base original não tem código de sinal, e
                        // sem código ela não modula: é o "none" da lista.
                        Field.choice("Modulating signal", "cdSignal", "none", "none", "constant", "constant",
                                "ramp", "ramp", "random", "random", "sine", "sine", "square", "square",
                                "trapezoid", "trapezoid", "triangle", "triangle").whenMissing(ReMoto.none),
                        Field.number("Start", "ms", "ini"),
                        Field.number("Stop", "ms", "fin"),
                        Field.number("Peak", "nA", "amp"),
                        Field.number("Frequency", "Hz", "freq"),
                        Field.number("Delay", "ms", "delay"),
                        Field.number("Width", "ms", "width")));
        return new LegacyScreen("injectedCurrent", "Injected Current",
                "Current injected straight into the cells of a pool, bypassing the synapses: a steady"
                        + " amplitude and a signal that shapes it over time.",
                List.of(new SelectorDef("pool", "Pool", conf -> options(pools(conf, true, true)), ReMoto.SOL).marking((conf, sel) -> withCurrent(conf), "editor.mark.current")),
                List.of(part),
                (conf, sel, items) -> {
                    for (Object o : items.get(0)) {
                        Current inj = (Current) o;
                        if (inj.getAmp() > ReMoto.maxAmpCurrent) {
                            inj.setAmp(ReMoto.maxAmpCurrent);
                        }
                        if (inj.getImax() > ReMoto.maxAmpCurrent) {
                            inj.setImax(ReMoto.maxAmpCurrent);
                        }
                    }
                    conf.setListInjectedCurrents(new ArrayList<>(items.get(0)));
                },
                List.of("Amplitudes are limited to " + ReMoto.maxAmpCurrent + " nA.", WIDTH_NOTE,
                        "Random: at each integration step a value is drawn between 0 and the Peak, and the current"
                                + " keeps it for the whole step. The noise it makes in the potential depends on the step:"
                                + " compare simulations with the same step."));
    }

    // ------------------------------------------------------------------ Neural Parameters (cont.)

    /** conductance.jsp / ConductanceAction: as cinco condutâncias dependentes de voltagem de um tipo. */
    private static LegacyScreen conductances() {
        List<SelectorDef> selectors = List.of(
                new SelectorDef("pool", "Pool", conf -> options(pools(conf, true, true)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN, ReMoto.IN), "editor.mark.cells"),
                new SelectorDef("type", "Neuron", (conf, sel) -> {
                    List<Field.Option> types = new ArrayList<>();
                    for (String category : new String[]{ReMoto.MN, ReMoto.IN}) {
                        for (Object o : conf.getNeuronTypes(sel.get("pool"), category)) {
                            String type = ((NeuronVO) o).getType();
                            types.add(new Field.Option(type, type));
                        }
                    }
                    return types;
                }, ReMoto.S).marking((conf, sel) -> presentTypes(conf, sel.get("pool")), "editor.mark.present"));
        Part part = new Part(null, Layout.LIST,
                (conf, sel) -> {
                    List<Object> list = new ArrayList<>();
                    String[][] specs = {{ReMoto.gNaM, ReMoto.excitatory}, {ReMoto.gNaH, ReMoto.excitatory},
                            {ReMoto.gKN, ReMoto.inhibitory}, {ReMoto.gKQ, ReMoto.inhibitory},
                            {ReMoto.gCaP, ReMoto.excitatory}};
                    for (String[] spec : specs) {
                        ConductanceVO vo = conf.getMarcovType(sel.get("pool"), spec[0] + "-" + sel.get("type"), spec[1]);
                        if (vo != null) {
                            list.add(vo);
                        }
                    }
                    return list;
                },
                item -> ((ConductanceVO) item).getCdConductanceType(),
                // the continuous membrane of the motoneurons (ContinuousMotoneuronMembrane) takes from
                // here the maximal conductances and the potentials of sodium, fast potassium and
                // calcium; its gates have rates of their own, and both potassium currents revert at
                // the potential of the fast one (NeuronFactory.continuousConductances)
                List.of(Field.number("Maximum conductance", "mS/cm²", "gmax")
                                .neverReadFor(LegacyScreens::sodiumInactivation, "editor.why.sodiumInactivation"),
                        Field.number("Equilibrium potential*", "mV", "e")
                                .neverReadFor(LegacyScreens::sodiumInactivation, "editor.why.sodiumInactivation")
                                .onlyWith(byMotoneuron().forItems(LegacyScreens::motoneuronSlowPotassium),
                                        ReMoto.mnModelPulse)
                                .because("editor.why.mn.slowPotassium"),
                        Field.number("Time-to-peak", "ms", "tpeak")
                                .neverReadFor(LegacyScreens::sodiumInactivation, "editor.why.sodiumInactivation")
                                .onlyWith(byMotoneuron().forItems(LegacyScreens::motoneuronChannel), ReMoto.mnModelPulse)
                                .because("editor.why.mn.rates")
                                .onlyWith(byPersistentCalcium().forItems(LegacyScreens::motoneuronCalcium),
                                        PersistentCalcium.ORIGINAL.code())
                                .because("editor.why.mn.calciumPulse"),
                        Field.number("Peak value of alpha", "1/ms", "alpha")
                                .onlyWith(byMotoneuron().forItems(LegacyScreens::motoneuronChannel), ReMoto.mnModelPulse)
                                .because("editor.why.mn.rates"),
                        Field.number("Peak value of beta", "1/ms", "beta")
                                .onlyWith(byMotoneuron().forItems(LegacyScreens::motoneuronChannel), ReMoto.mnModelPulse)
                                .because("editor.why.mn.rates")));
        return new LegacyScreen("conductance", "Parameters of the voltage-dependent conductances",
                "The voltage-dependent channels of one neuron type: sodium, fast and slow potassium and"
                        + " the dendritic calcium current, each with its conductance, its equilibrium potential and"
                        + " the rates of its gates.", selectors,
                List.of(part),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    conf.setNeuronIonicConductances(new ArrayList<>(items.get(0)));
                },
                List.of("* with respect to resting potential"));
    }

    /** markov.jsp / MarkovAction ("Kinetic Properties" das sinapses de um pool). */
    private static LegacyScreen kineticProperties() {
        Part part = new Part(null, Layout.LIST,
                (conf, sel) -> conf.getSynapticDynamics(sel.get("pool")),
                item -> {
                    ConductanceVO c = (ConductanceVO) item;
                    // two lines of a type are its excitatory and its inhibitory synapses, by the sign of
                    // the reversal potential: the type alone named both the same (issue #72, S21)
                    return c.getCdConductanceType() + " (" + EditorTexts.t(c.getPolarity())
                            + (c.getCdNucleusPre() == null ? "" : ", " + Messages.msg("editor.matrix.from") + " " + c.getCdNucleusPre())
                            + ")";
                },
                List.of(Field.number("Transmitter", "mM", "tmax"),
                        Field.number("Time-to-peak", "ms", "tpeak"),
                        Field.number("Forward rate", "1/ms", "alpha"),
                        Field.number("Backward rate", "1/ms", "beta"),
                        Field.number("Reversal potential", "mV", "e")));
        return new LegacyScreen("markov", "Synapses - kinetics",
                "The kinetics of the synapses that arrive at a pool: how much transmitter a spike"
                        + " releases, how fast the receptors bind it and let it go, and which way the current then"
                        + " flows.",
                List.of(new SelectorDef("pool", "Pool", conf -> options(pools(conf, true, true)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN, ReMoto.IN), "editor.mark.cells")),
                List.of(part),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    conf.setListMarkovTypes(new ArrayList<>(items.get(0)));
                },
                List.of("Each line is one kind of synapse that reaches the pool, excitatory or inhibitory by the"
                                + " sign of its reversal potential. The kinetics are those"
                                + " of Destexhe et al. (1994), summed over the synapses of a compartment as in"
                                + " Lytton (1996): a presynaptic spike releases transmitter at the concentration"
                                + " below for the time-to-peak, the bound fraction rises towards αT/(αT+β) with the"
                                + " time constant 1/(αT+β), and falls with 1/β once the pulse ends.",
                        "Reversal potential: with respect to the resting potential, so a positive value"
                                + " depolarizes the cell (excitatory) and a negative one hyperpolarizes it"
                                + " (inhibitory). How strong each pathway is, and where it lands, are on the"
                                + " Synapses - connections screen."));
    }

    /** dynamics.jsp / DynamicsAction: depressão ou facilitação de cada sinapse do pool. */
    private static LegacyScreen synapticDynamics() {
        Part part = new Part(null, Layout.LIST,
                (conf, sel) -> {
                    List<Object> list = new ArrayList<>();
                    for (Object o : conf.getDynamicTypes()) {
                        if (sel.get("pool").equals(((DynamicVO) o).getCdNucleus())) {
                            list.add(o);
                        }
                    }
                    return list;
                },
                item -> {
                    DynamicVO d = (DynamicVO) item;
                    return d.getCdNucleusPre() + " → " + d.getCdNucleus() + " (" + d.getCdConductanceType() + ")";
                },
                List.of(Field.choice("Type", "dynamicType", "N", "none", "D", "Depressing", "F", "Facilitating"),
                        // a time constant of 0 or less, or a negative variation, has no meaning (issue #72, S16)
                        Field.number("Variation", "%", "variation").between(0.0, null),
                        Field.number("Time constant", "ms", "tau").above(0)));
        return new LegacyScreen("dynamics", "Synapses - dynamics",
                "Whether a synapse gets weaker or stronger as it is used, and how fast it recovers.",
                List.of(new SelectorDef("pool", "Pool", conf -> options(pools(conf, true, true)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN, ReMoto.IN), "editor.mark.cells")),
                List.of(part),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    for (Object o : items.get(0)) {
                        conf.setDynamicType((DynamicVO) o);
                    }
                },
                List.of("Depression and facilitation of Capek and Esplin (1977) and Kohn et al. (1995):"
                                + " at every presynaptic spike the maximum conductance of that synapse falls"
                                + " (depressing) or rises (facilitating) by the variation, in per cent, and returns"
                                + " to its resting value with the time constant below.",
                        "With the type \"none\", every spike of that pathway has the same conductance,"
                                + " which is what the public scenarios use unless they say otherwise."));
    }

    // ------------------------------------------------------------------ Proprioceptors

    /**
     * Sinais no tempo que o site antigo não tinha (o ângulo imposto, o fusimotor): uma linha por
     * sinal, com os mesmos campos do comando descendente; ficam no settings do cenário.
     */
    private static Part signalPart(String title, java.util.function.Function<Configuration, List<Object>> signals) {
        // as formas de sinal da tela Descending Commands (aqui, e não num campo estático, que as telas
        // são registradas antes de os campos estáticos serem iniciados)
        String[] shapes = {"none", "none", "constant", "constant", "ramp", "ramp", "random", "random",
                "sine", "sine", "square", "square", "trapezoid", "trapezoid", "triangle", "triangle", "AM", "AM",
                "series", "series"};
        return new Part(title, Layout.LIST,
                (conf, sel) -> signals.apply(conf),
                item -> switch (String.valueOf(((ModulatingSignal) item).getCdNeuronType())) {
                    case "jointAngle" -> "Ankle angle [deg]";
                    case "gammaDynamic" -> "Gamma dynamic [spikes/s]";
                    case "gammaStatic" -> "Gamma static [spikes/s]";
                    case "jointTorque" -> "Torque on the foot [N·m]";
                    default -> "Signal";
                },
                List.of(Field.choice("Modulation", "cdSignal", shapes),
                        Field.number("Start", "ms", "tini"),
                        Field.number("Stop", "ms", "tfin"),
                        Field.number("Peak", null, "amp"),
                        Field.number("Frequency", "Hz", "freq"),
                        Field.number("Delay", "ms", "delay"),
                        Field.number("Width", "ms", "width"),
                        Field.number("Modulating frequency", "Hz", "modFreq"),
                        Field.number("Modulating factor", null, "modFactor"),
                        Field.text("Series points: time [ms] and value", "seriesText")));
    }

    /**
     * muscleSpindle.jsp / MuscleSpindleAction e golgiTendonOrgan.jsp numa tela só: os dois
     * proprioceptores, cada um no seu bloco. Nenhum dos dois grava nada além dos campos.
     */
    private static LegacyScreen proprioceptors() {
        // The spindle is integrated when the muscle is the Hill one or the joint moves
        // (MusculotendonSuperClass.atualize: with the isometric ankle, imposed or not, only the Hill
        // muscle updates it); the fusimotor drive and the gains are of the Mileusnic spindle
        Part spindle = integrated(confPart("Muscle spindle", List.of(
                spindleModel(),
                Field.number("Gamma dynamic", "spikes/s", "gammaDynamic")
                        .onlyWith(bySpindle(), ReMoto.spindleModelMileusnic),
                Field.number("Gamma static", "spikes/s", "gammaStatic")
                        .onlyWith(bySpindle(), ReMoto.spindleModelMileusnic),
                Field.number("Gain of bag1 fiber primary afferent activity", null, "primaryBag1Gain")
                        .onlyWith(bySpindle(), ReMoto.spindleModelMileusnic),
                Field.number("Gain of bag 2 and chain fibers primary afferent activity", null, "primaryBag2AndChainGain")
                        .onlyWith(bySpindle(), ReMoto.spindleModelMileusnic),
                Field.number("Gain of bag 2 and chain fibers secondary afferent activity", null, "secondaryBag2AndChainGain")
                        .onlyWith(bySpindle(), ReMoto.spindleModelMileusnic),
                spindleChain().onlyWith(bySpindle(), ReMoto.spindleModelMileusnic),
                spindleMass().onlyWith(bySpindle(), ReMoto.spindleModelMileusnic))));
        Part fusimotor = integrated(signalPart("Fusimotor drive over time (added to the values above)",
                conf -> List.of(conf.getGammaDynamicSignal(), conf.getGammaStaticSignal()))
                .onlyWith(bySpindle(), ReMoto.spindleModelMileusnic));
        Part gto = confPart("Golgi tendon organ", List.of(
                Field.choice("Model", "cdGtoModel", ReMoto.lumpedGtoModelCrago, "Crago")));
        return new LegacyScreen("proprioceptors", "Proprioceptors",
                "The muscle spindle, which turns the length and the velocity of each muscle into the"
                        + " firing of its Ia and II afferents, with the fusimotor drive that sets how sensitive it"
                        + " is; and the Golgi tendon organ, which turns the force of each muscle into the firing"
                        + " of its Ib afferents.", List.of(), List.of(spindle, fusimotor, gto),
                (conf, sel, items) -> { },
                List.of(SETTINGS_NOTE,
                        "Fusimotor drive over time: each signal is added to the constant rate above (a negative"
                                + " total counts as 0); with \"none\", the rate stays constant. Only the Mileusnic"
                                + " spindle uses it. The spindle is integrated with the Hill muscle model, or with"
                                + " any muscle model when the joint is the inverted pendulum or the position task.",
                        "Chain fiber: the original program never sets the gains of this fiber, so the two"
                                + " gains \"of bag 2 and chain\" above reach bag 2 only. \"With the gains of bag 2\","
                                + " the chain fiber adds its own part to the Ia and to the II, as in Mileusnic et al."
                                + " (2006): the rate of the II about doubles, and so does the part of the Ia that"
                                + " follows the length and the static drive.",
                        "Mass of the intrafusal fibers: Mileusnic et al. (2006) added it after fitting the model, so"
                                + " that it is numerically stable, and saw no effect of it on their ramps. On the fast"
                                + " stretches of a reflex it has one: the acceleration of the muscle raises the firing"
                                + " of the Ia afferents. With \"No mass\", the spindle is the model as it was fitted.",
                        "Crago model: the force of the muscle drives the firing of its Ib afferents. It"
                                + " is the only model there is, so there is nothing else to choose here. The Ib"
                                + " fibers themselves are on the Sensory Fibers screen, and where they arrive is on"
                                + " the Synapses - connections screen.",
                        WIDTH_NOTE));
    }

    /** A block of the spindle: read when the muscle is the Hill one or the joint is one that moves. */
    private static Part integrated(Part part) {
        return part.onlyWith(byMuscle(), ReMoto.Hill).or(byJoint(), "pendulum", "position");
    }

    // ------------------------------------------------------------------ Joint, Musculotendon, EMG

    /** A carga da tarefa de posicao e uma fracao da contracao voluntaria maxima. */
    private static final double MAXIMUM_MVC_FRACTION = 1;

    /** joint.jsp / JointAction. */
    private static LegacyScreen joint() {
        Part part = confPart(null, List.of(
                jointModel(),
                Field.number("Ankle initial angle", "deg", "jointAngle"),
                Field.number("Knee angle", "deg", "kneeAngle"),
                Field.number("Load of the position task (fraction of the MVC)", null, "percentageOfMVC")
                        .clampedTo(0.0, MAXIMUM_MVC_FRACTION).onlyWith(byJoint(), "position")));
        Part imposed = signalPart("Imposed ankle angle (added to the initial angle)",
                conf -> List.of(conf.getJointAngleSignal())).onlyWith(byJoint(), ReMoto.imposedAngle);
        return new LegacyScreen("joint", "Joint Parameters",
                "The ankle: its model, the angle it starts from, the knee angle that fixes the geometry,"
                        + " and the load it works against in the position task.", List.of(), List.of(part, imposed),
                (conf, sel, items) -> {
                    // Sem faixa validada, quem digitasse 15 pensando em "15%" receberia
                    // 15 x 79 N.m = 1185 N.m de carga: erro de cem vezes, em silencio. O rotulo e a
                    // nota dizem fracao; o nome herdado da propriedade diz "percentage", e e o nome
                    // que convida ao erro.
                    if (conf.getpercentageOfMVC() < 0) {
                        conf.setpercentageOfMVC(0);
                    } else if (conf.getpercentageOfMVC() > MAXIMUM_MVC_FRACTION) {
                        conf.setpercentageOfMVC(MAXIMUM_MVC_FRACTION);
                    }
                },
                List.of("Joint: Ankle. The converted scenarios only have data for the ankle nuclei"
                                + " (SOL, MG, LG, TA); the metacarpophalangeal and wrist joints are not available.",
                        "Load of the position task: a fraction between 0 and 1 — 0.15 is 15% of the 79 N·m. A value outside the range is brought back into it when saving: without that, typing 15 for 15% would apply 1185 N·m, a hundred times the intended load.",
                        "Load of the position task: with the joint model \"Position Task\", the fraction of the"
                                + " maximum voluntary torque (79 N·m) that the pedal opposes to the foot; it does"
                                + " nothing in the other joint models.",
                        "Imposed ankle angle: with the joint model \"Imposed angle (perturbation)\", the ankle"
                                + " follows the initial angle plus this signal, in degrees (a ramp-and-hold stretch,"
                                + " a sine, steps...), and the muscle lengths follow it. The spindles only respond"
                                + " with the Hill muscle model, which computes the fascicle length. With the"
                                + " modulation \"series\", the angle follows the points (time and value separated"
                                + " by a space, the points by \";\"), linearly interpolated: any trajectory.",
                        WIDTH_NOTE,
                        SETTINGS_NOTE));
    }

    /**
     * What the engine reads and no screen edits, for the screen of the same subject: it is written in
     * the file of the scenario only, and the table of the parameters (issue #225) shows it with the
     * others, or it would hide what makes two scenarios differ. {@code ScenarioParametersTest} finds
     * the settings of the public scenarios that are neither on a screen nor here.
     */
    static Optional<LegacyScreen> onlyInTheFile(String screen) {
        List<Part> parts = switch (screen) {
            // the train of the original has a modulating signal of its own (TINI, TFIN, AMP, FREQ and
            // DELAY of the table NERVE), of which the screen has the shape and the width
            case "stimulation" -> List.of(new Part("Modulation of the stimulus (only in the file of the scenario)",
                    Layout.LIST, (conf, sel) -> conf.getNerves(), item -> ((NerveVO) item).getCdNerve(),
                    modulated(Field.number("Start", "ms", "modulating_tini"),
                            Field.number("Stop", "ms", "modulating_tfin"),
                            Field.number("Peak", "Hz", "modulating_amp"),
                            Field.number("Frequency", "Hz", "modulating_freq"),
                            Field.number("Delay", "ms", "delay"))));
            case "joint" -> List.of(
                    confPart("Foot of the position task (only in the file of the scenario)", List.of(
                            Field.number("Stiffness of the joint", "N·m/rad", "positionJointStiffness")
                                    .byDefault(PositionTaskAnkle.ORIGINAL_JOINT_ELASTICITY),
                            Field.number("Viscosity of the joint", "N·m·s/rad", "positionJointViscosity")
                                    .byDefault(PositionTaskAnkle.ORIGINAL_JOINT_VISCOSITY),
                            Field.number("Inertia of the foot", "kg·m²", "positionJointInertia")
                                    .byDefault(PositionTaskAnkle.ORIGINAL_FOOT_INERTIA)))
                            .onlyWith(byJoint(), "position"),
                    signalPart("External torque on the foot (only in the file of the scenario)",
                            conf -> List.of(conf.getJointTorqueSignal())).onlyWith(byJoint(), "position"));
            default -> List.of();
        };
        return parts.isEmpty() ? Optional.empty() : Optional.of(new LegacyScreen(screen, null, null, List.of(), parts,
                (conf, sel, items) -> { }, List.of()));
    }

    /** The fields of the modulating signal of a nerve, which the engine does not read without one. */
    private static List<Field> modulated(Field... fields) {
        Field shape = nerveModulation();
        String[] signals = shape.options().stream().map(Field.Option::value).filter(v -> !v.equals(ReMoto.none))
                .toArray(String[]::new);
        return java.util.Arrays.stream(fields).map(f -> f.onlyWith(ModelChoice.ofItem(shape), signals)).toList();
    }

    /** musculotendon.jsp / MusculotendonAction. */
    private static LegacyScreen musculotendon() {
        Part socds = new Part("Twitch parameters (second-order critically-damped system)", Layout.MATRIX,
                (conf, sel) -> conf.getMotorUnitTypes(sel.get("pool")),
                item -> ((MotorUnitVO) item).getType(),
                List.of(Field.number("Peak", "N", "twitchTension1", "twitchTension2"),
                        Field.number("Time-to-peak", "ms", "contractionTime1", "contractionTime2")))
                // the same two numbers of the screen Muscles and EMG: also the Hill activation and
                // the peak and the time-to-peak of the Raikova-Aladjov twitch
                .onlyWith(byMuscle(), ReMoto.SOCDS, ReMoto.Raikova, ReMoto.Hill);
        // Stored in the settings once someone changes them (LegacySettings.MOTOR_UNIT_RAIKOVA). The
        // distributed-moments muscle also reads the half relaxation time, as the length of the
        // window in which a spike still counts
        Part raikova = new Part("Twitch parameters (Raikova-Aladjov model)", Layout.MATRIX,
                (conf, sel) -> conf.getMotorUnitTypes(sel.get("pool")),
                item -> ((MotorUnitVO) item).getType(),
                // the Hill muscle reads them too when its activation is that of ReMoto_AIDP (issue #88):
                // the muscle is one of those listed first, and the activation is that of Raikova or
                // the muscle is one that reads them whatever the activation
                List.of(Field.number("Peak", "N", "twitchTension1Raikova", "twitchTension2Raikova")
                                .onlyWith(byMuscle(), ReMoto.Raikova, ReMoto.Hill)
                                .onlyWith(byHillActivation(), MotorUnitVO.HILL_RAIKOVA)
                                .or(byMuscle(), ReMoto.Raikova),
                        Field.number("Time-to-peak", "ms", "contractionTime1Raikova", "contractionTime2Raikova")
                                .onlyWith(byMuscle(), ReMoto.Raikova, ReMoto.Hill)
                                .onlyWith(byHillActivation(), MotorUnitVO.HILL_RAIKOVA)
                                .or(byMuscle(), ReMoto.Raikova),
                        Field.number("Half relaxation time", "ms", "halfRelaxationTimeRaikova1", "halfRelaxationTimeRaikova2")
                                .onlyWith(byMuscle(), ReMoto.Raikova, ReMoto.DistributionMoments, ReMoto.Hill)
                                .onlyWith(byHillActivation(), MotorUnitVO.HILL_RAIKOVA)
                                .or(byMuscle(), ReMoto.Raikova, ReMoto.DistributionMoments)));
        Part hill = new Part("Mechanical parameters (Hill-type model)", Layout.MATRIX,
                (conf, sel) -> {
                    MuscleVO vo = conf.getMuscle(sel.get("pool"), ReMoto.Hill);
                    return vo == null ? List.of() : List.of(vo);
                },
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Optimal Length", "m", "optimalLength"),
                        Field.number("Maximum Muscle Force", "N", "maximumMuscleForce"),
                        Field.number("Mass", "Kg", "muscleMass"),
                        Field.number("Viscosity Coeficient", "F0.s/L0M", "viscosityCoeficient"),
                        Field.number("Elastic Coeficient (Parallel Element)", "F0/L0M", "elasticCoeficientOfParallelElement"),
                        Field.number("Pennation Angle", "deg", "pennationAngle"),
                        Field.number("Slack Tendon Length", "m", "slackTendonLength"),
                        Field.number("Toe curvature", "L0T", "k_T"),
                        Field.number("Tendon Stiffness", "F0/L0T", "c_T"),
                        Field.number("Length at linear region onset", "L0T", "LR_T")))
                .onlyWith(byMuscle(), ReMoto.Hill);
        // one value for the muscle (issues #88 and #118), read from its first type and copied to the
        // others on saving; after the other parts, so their field names stay as they were
        Part hillModels = new Part("Hill-type model: activation and acceleration (new in ReMoto 4)", Layout.MATRIX,
                (conf, sel) -> firstOf(conf.getMotorUnitTypes(sel.get("pool"))),
                item -> EditorTexts.t("Value"),
                List.of(hillActivation(),
                        Field.choice("Acceleration", "hillAcceleration",
                                MotorUnitVO.HILL_ACCELERATION_REMOTO, "Of the original",
                                MotorUnitVO.HILL_ACCELERATION_FORTRAN, "Of ReMoto_AIDP")
                                .whenMissing(MotorUnitVO.HILL_ACCELERATION_REMOTO)))
                .onlyWith(byMuscle(), ReMoto.Hill);
        // one value for the muscle (issue #176), in every muscle model. Last, so the field names of the
        // parts before it stay as they were
        Part momentArm = new Part("Moment arm at the ankle (new in ReMoto 4.9)", Layout.MATRIX,
                (conf, sel) -> firstOf(conf.getMotorUnitTypes(sel.get("pool"))),
                item -> EditorTexts.t("Value"),
                List.of(Field.number("Scale of the moment arm", null, "momentArmScale")
                        .between(0.01, MotorUnitVO.MOMENT_ARM_SCALE_MAX).byDefault(1)));
        return new LegacyScreen("musculotendon", "Muscles and Tendons",
                "The mechanics of the muscle and of its tendon, in the parameters of whichever muscle"
                        + " model is in use.",
                List.of(new SelectorDef("pool", "Muscle", conf -> options(pools(conf, true, false)), ReMoto.SOL).marking((conf, sel) -> present(conf, ReMoto.MN), "editor.mark.mn")),
                List.of(socds, raikova, hill, hillModels, momentArm),
                (conf, sel, items) -> {
                    if (!items.get(3).isEmpty()) {
                        MotorUnitVO first = (MotorUnitVO) items.get(3).get(0);
                        for (Object o : conf.getMotorUnitTypes(sel.get("pool"))) {
                            ((MotorUnitVO) o).setHillActivation(first.getHillActivation());
                            ((MotorUnitVO) o).setHillAcceleration(first.getHillAcceleration());
                        }
                    }
                    if (!items.get(4).isEmpty()) {
                        Double scale = ((MotorUnitVO) items.get(4).get(0)).getMomentArmScale();
                        for (Object o : conf.getMotorUnitTypes(sel.get("pool"))) {
                            ((MotorUnitVO) o).setMomentArmScale(scale);
                        }
                    }
                    conf.setTwitchParameters(items.get(0));
                    if (!items.get(2).isEmpty()) {
                        conf.setMuscle(sel.get("pool"), ReMoto.Hill, (MuscleVO) items.get(2).get(0));
                    }
                },
                List.of("The parameters used depend on the muscle model chosen in Muscles and EMG.",
                        "Activation of the Hill-type model: the twitch of second order of the original, or that of"
                                + " ReMoto_AIDP, where each spike adds the Raikova-Aladjov twitch of its unit, inside 10"
                                + " half relaxations, and the sum goes through the saturation of that model. With it, the"
                                + " Hill-type muscle reads the Raikova-Aladjov parameters above. One value for the muscle.",
                        "Acceleration of the Hill-type model: that of the original, (F_T\u00B7cos \u03B1 \u2212"
                                + " F\u00B7cos\u00B2 \u03B1)/m, or that of ReMoto_AIDP, (F_T \u2212 F\u00B7cos \u03B1)/(m\u00B7cos"
                                + " \u03B1), the first divided by cos\u00B2 \u03B1. The static equilibrium is the same; the"
                                + " effective inertia is m\u00B7cos \u03B1 against m/cos \u03B1. One value for the muscle.",
                        "Scale of the moment arm: a factor of the moment arm of the muscle at the ankle and of the"
                                + " change of its length with the angle; the length at 0\u00B0 stays. 1 is the arm of the"
                                + " original, a fit to the leg model of Arnold et al. (2010). One value for the muscle, in"
                                + " every muscle model."));
    }

    // ------------------------------------------------------------------ apoio

    /** Núcleos motores e/ou de interneurônios, sem o DT (como os Actions originais). */
    static List<Nucleus> pools(Configuration conf, boolean motor, boolean interneurons) {
        List<Nucleus> list = new ArrayList<>();
        if (motor) {
            for (Object o : conf.getNuclei(ReMoto.MNs)) {
                Nucleus n = (Nucleus) o;
                if (!n.getCd().equals(ReMoto.DT) && !n.getCd().equals(ReMoto.IN_ext) && !n.getCd().equals(ReMoto.IN_flex)) {
                    list.add(n);
                }
            }
        }
        if (interneurons) {
            for (Object o : conf.getNuclei(ReMoto.INs)) {
                Nucleus n = (Nucleus) o;
                if (!n.getCd().equals(ReMoto.DT)) {
                    list.add(n);
                }
            }
        }
        return list;
    }

    /**
     * The pools that have, in the scenario, a group of the given categories that the engine builds:
     * ACTIVE, with a QUANTITY above zero (NetworkFactory skips the others). The same rule as the
     * figure of the structure (ModelPresence).
     */
    static java.util.Set<String> present(Configuration conf, String... categories) {
        java.util.Set<String> pools = new java.util.HashSet<>();
        for (Object o : conf.getNeuronTypes()) {
            NeuronVO n = (NeuronVO) o;
            if (n.isActive() && n.getQuantity() > 0 && java.util.Arrays.asList(categories).contains(n.getCategory())) {
                pools.add(n.getCdNucleus());
            }
        }
        return pools;
    }

    /** The types of a pool that the engine builds (ACTIVE, QUANTITY above zero). */
    static java.util.Set<String> presentTypes(Configuration conf, String pool) {
        java.util.Set<String> types = new java.util.HashSet<>();
        for (Object o : conf.getNeuronTypes()) {
            NeuronVO n = (NeuronVO) o;
            if (n.isActive() && n.getQuantity() > 0 && pool != null && pool.equals(n.getCdNucleus())) {
                types.add(n.getType());
            }
        }
        return types;
    }

    /**
     * The pools with a current that reaches a cell: ACTIVE, with an amplitude or a signal with a
     * peak, on a group that exists (StimulationFactory injects only into the cells it built).
     */
    static java.util.Set<String> withCurrent(Configuration conf) {
        java.util.Set<String> pools = new java.util.HashSet<>();
        for (Object o : conf.getInjectedCurrents()) {
            Current c = (Current) o;
            boolean signal = c.getCdSignal() != null && !ReMoto.none.equalsIgnoreCase(c.getCdSignal());
            NeuronVO n = conf.getNeuronType(c.getCdNucleus(), c.getCdNeuronType());
            if (c.isActive() && (c.getImax() != 0 || signal && c.getAmp() != 0)
                    && n != null && n.isActive() && n.getQuantity() > 0) {
                pools.add(c.getCdNucleus());
            }
        }
        return pools;
    }

    static List<Field.Option> options(List<Nucleus> nuclei) {
        return nuclei.stream().map(n -> new Field.Option(n.getCd(), poolName(n.getName()))).toList();
    }

    /**
     * The name of a pool as the screens show it. The scenarios name the TA pool "Tibial anterior",
     * which is the Portuguese name; in English the muscle is the tibialis anterior (issue #72, S22).
     * The stored name is left as it is, so that saved scenarios and their hashes do not change.
     */
    static String poolName(String stored) {
        return "Tibial anterior".equals(stored) ? "Tibialis anterior" : stored;
    }

    /**
     * O título do grupo de uma linha de Elementos neurais: o que aquelas células são e de que
     * músculo. O núcleo sai do rótulo da linha e vem para cá, porque ele se repete em seis linhas
     * seguidas.
     */
    private static String poolGroup(String cdNucleus, String category) {
        String muscle = switch (cdNucleus) {
            case ReMoto.SOL -> "the soleus (SOL)";
            case ReMoto.MG -> "the medial gastrocnemius (MG)";
            case ReMoto.LG -> "the lateral gastrocnemius (LG)";
            case ReMoto.TA -> "the tibialis anterior (TA)";
            case ReMoto.IN_ext -> "the extensors (SOL, MG and LG)";
            case ReMoto.IN_flex -> "the flexors (TA)";
            default -> cdNucleus;
        };
        return switch (category) {
            case ReMoto.MN -> "Motoneurons of " + muscle;
            case ReMoto.AF -> "Sensory afferents of " + muscle;
            case ReMoto.IN -> "Interneurons of " + muscle;
            default -> category + " — " + muscle;
        };
    }

    /**
     * O rótulo da linha: a sigla que os artigos citam, e ao lado o que ela é. Sem isso a tela pede
     * que se decida ligar ou desligar "gII" sem dizer o que gII faz.
     */
    private static String typeLabel(String type) {
        return switch (type) {
            case ReMoto.S -> "S — slow, fatigue-resistant";
            case ReMoto.FR -> "FR — fast, fatigue-resistant";
            case ReMoto.FF -> "FF — fast, fatigable";
            case ReMoto.Ia -> "Ia — from the muscle spindle: length and velocity";
            case ReMoto.II -> "II — from the muscle spindle: length";
            case ReMoto.Ib -> "Ib — from the Golgi tendon organ: force";
            case ReMoto.RC -> "RC — Renshaw cell, recurrent inhibition";
            case ReMoto.IaIn -> "IaIn — reciprocal Ia inhibition";
            case ReMoto.IbIn -> "IbIn — Ib inhibition, from the tendon organ";
            case ReMoto.gII -> "gII — group II interneuron";
            default -> type;
        };
    }
}
