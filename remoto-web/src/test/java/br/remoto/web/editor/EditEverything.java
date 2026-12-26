package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Edita todas as telas do editor de uma vez, com valores determinísticos, e resume a gravação num
 * hash. Os valores de referência foram gerados com o {@code ConfigurationDAO} original gravando
 * num HSQLDB, antes de o editor passar a gravar sem banco.
 */
final class EditEverything {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private EditEverything() {
    }

    /**
     * Em cada tela, na seleção padrão e em cada opção do primeiro seletor, muda todos os campos:
     * números por um fator, inteiros por um incremento, uma em cada cinco caixas e uma em cada
     * quatro escolhas.
     *
     * @return os erros de validação
     */
    static List<String> edit(LegacyEditor editor) {
        List<String> errors = new ArrayList<>();
        int k = 0;
        // As referências foram geradas percorrendo o menu do site original, em que "Simulation"
        // era o último grupo e a estimulação vinha antes dele; o fator de cada campo depende da
        // posição dele no percurso, então a edição segue aquela ordem, e não a do menu de hoje.
        // O fuso e o órgão de Golgi, que eram duas telas seguidas, são hoje a tela Proprioceptors.
        // A tela Biomechanical Elements saiu (02/12/2026) e é refeita abaixo, antes de Joint; a
        // Electromyogram foi para Muscle and EMG (03/12/2026) e é refeita depois de Musculotendon.
        List<String> order = List.of("input", "network", "synapse", "markov", "dynamics", "conductance",
                "motoneuron", "interneuron", "sensory", "proprioceptors", "joint",
                "motorunit", "musculotendon", "stimulation", "injectedCurrent", "start");
        List<LegacyScreens.MenuItem> all = new ArrayList<>();
        LegacyScreens.menu().forEach(g -> all.addAll(g.items()));
        assertMenu(all, order);
        all.sort(java.util.Comparator.comparing(i -> order.indexOf(i.id())));
        for (LegacyScreens.MenuItem item : all) {
            if (item.id().equals("joint")) {
                k = oldBiomechanicalElements(editor, k, errors);
            }
            {
                ScreenView first = editor.view(item.id(), Map.of());
                List<Map<String, String>> selections = new ArrayList<>();
                selections.add(Map.of());
                if (!first.selectors().isEmpty()) {
                    ScreenView.Selector s0 = first.selectors().get(0);
                    for (Field.Option o : s0.options()) {
                        selections.add(Map.of(s0.name(), o.value()));
                    }
                }
                for (Map<String, String> selection : selections) {
                    ScreenView view = editor.view(item.id(), selection);
                    Map<String, String> sel = new LinkedHashMap<>();
                    view.selectors().forEach(s -> sel.put(s.name(), s.selected()));
                    Map<String, String> form = new LinkedHashMap<>();
                    for (ScreenView.Section section : view.sections()) {
                        for (ScreenView.Row row : section.rows()) {
                            if (item.id().equals("markov") && row.label().startsWith("gII")) {
                                // the synapses onto the gII interneurons, hidden from this screen before issue #55: the
                                // reference never edited them, so they stay as they were and do not count
                                continue;
                            }
                            for (ScreenView.Cell cell : row.cells()) {
                                if (cell.name().endsWith(".indexStoreVm1") || cell.name().endsWith(".indexStoreVm2")
                                        || cell.name().endsWith(".distanceDecay") || cell.name().endsWith(".rateSeries")
                                        || cell.name().endsWith(".blockedAxons")
                                        || cell.name().endsWith(".persistentSodium1")
                                        || cell.name().endsWith(".persistentSodium2")
                                        || cell.name().endsWith(".slowPotassiumActivation1")
                                        || cell.name().endsWith(".slowPotassiumActivation2")
                                        || cell.name().endsWith(".motoneuronLoss")
                                        || cell.name().endsWith(".reinnervation")
                                        || cell.name().endsWith(".reinnervationRule")
                                        || cell.name().endsWith(".recurrentDischarge")
                                        || cell.name().endsWith(".recurrentReference")
                                        || cell.name().endsWith(".fasciculationRate")
                                        || cell.name().endsWith(".fasciculationOrigin")
                                        // the weight of the tracts by the size of the motoneuron (issue #159)
                                        || cell.name().endsWith(".tractSizeWeight")
                                        || cell.name().endsWith(".persistentModulation")
                                        || cell.name().endsWith(".afferentLoss")
                                        || cell.name().endsWith(".percentageOfMVC")
                                        || cell.name().endsWith(".cdMotoneuronModel")
                                        // the curves of the MUAP, the activation and the acceleration of the
                                        // Hill muscle, the order of the tracts over time and the Gaussian of
                                        // the velocities (issues #86 to #89 and #118)
                                        || cell.name().endsWith(".muapModel")
                                        // the share of the first-order curve of the MUAP (issue #158)
                                        || cell.name().endsWith(".muapFirstOrderFraction")
                                        || cell.name().endsWith(".hillActivation")
                                        || cell.name().endsWith(".hillAcceleration")
                                        // the scale of the moment arm at the ankle (issue #176)
                                        || cell.name().endsWith(".momentArmScale")
                                        || cell.name().endsWith(".orderSeries")
                                        // the delays of the synapses of a tract drawn one by one (issue #166)
                                        || cell.name().endsWith(".synapticDelaySpread")
                                        || cell.name().endsWith(".velocityGaussian")
                                        // the fatigability of the motor units (issue #105)
                                        || cell.name().endsWith(".fatigability")
                                        // the mass of the intrafusal fibers (issue #154)
                                        || cell.name().endsWith(".spindleMass")
                                        // the chain fiber of the spindle (issue #197)
                                        || cell.name().endsWith(".spindleChain")
                                        // the persistent calcium of the pulse membrane (issue #186)
                                        || cell.name().endsWith(".persistentCalcium")
                                        // the crosstalk of the EMG at the electrode (issue #111)
                                        || cell.name().endsWith(".fraction")
                                        // the temperatures and the size of the limb, which show their
                                        // default since issue #140 and before were left empty here
                                        || cell.name().endsWith(".skinTemperature")
                                        || cell.name().endsWith(".nodeTemperature")
                                        || cell.name().endsWith(".distanceScale")) {
                                    continue; // campo novo, que o DAO original não gravava: a referência é anterior a ele
                                }
                                if (item.id().equals("joint") && cell.name().endsWith(".cdJointModel")
                                        || item.id().equals("motorunit") && cell.name().endsWith(".cdEMGModel")) {
                                    continue; // editado na tela antiga refeita, onde ficava
                                }
                                if ((item.id().equals("joint") || item.id().equals("proprioceptors")
                                        || item.id().equals("sensory")) && cell.name().startsWith("p1.")
                                        || item.id().equals("stimulation") && cell.name().startsWith("p2.")
                                        || item.id().equals("stimulation") && cell.name().startsWith("p4.")) {
                                    // partes novas, posteriores à referência: sinais no tempo (ângulo imposto,
                                    // fusimotor), ordem gama dos aferentes, pulso e limiar do estímulo do nervo,
                                    // temperatura da pele e escala das distâncias (issue #124)
                                    continue;
                                }
                                if (item.id().equals("synapse") && cell.name().startsWith("p2.")) {
                                    continue; // inibição pré-sináptica (issue #92), posterior à referência
                                }
                                if (cell.name().endsWith(".value")) {
                                    // as constantes de MISCELLANEOUS, agora espalhadas pelas telas do que elas
                                    // regulam: são editadas abaixo, onde a tela "Miscellaneous" ficava
                                    continue;
                                }
                                if (cell.name().endsWith(".std")) {
                                    // o Std dos tratos existia na referência, mas o DAO original o perdia ao
                                    // gravar; hoje fica no settings. Conta na numeração e fica como estava.
                                    k++;
                                    continue;
                                }
                                if (cell.name().contains("Raikova")) {
                                    // the Raikova-Aladjov twitch was in the reference, but the original DAO
                                    // had no column for it and lost it on saving; today it goes to the
                                    // settings. It counts in the numbering and stays as it was.
                                    k++;
                                    continue;
                                }
                                k++;
                                form.put(cell.name(), changed(cell, k, item.id().equals("stimulation")));
                            }
                        }
                    }
                    errors.addAll(editor.apply(item.id(), sel, form).stream()
                            .map(e -> item.id() + sel + ": " + e).toList());
                }
                if (item.id().equals("musculotendon")) {
                    k = oldElectromyogram(editor, k, errors);
                    k = oldMiscellaneous(editor, k, errors);
                }
            }
        }
        return errors;
    }

    /**
     * A tela "Miscellaneous" do original, refeita aqui no lugar em que ela ficava no menu (depois
     * de Electromyogram) e com a numeração de campos de então (01/12/2026). A tela saiu do editor e
     * cada constante foi para a tela do que ela regula; percorrida assim, a edição tem de gravar
     * exatamente o mesmo que antes, e os hashes de referência não mudam. Se mudarem, a mudança de
     * lugar mexeu em algo além de onde o valor é editado.
     */
    private static int oldMiscellaneous(LegacyEditor editor, int k, List<String> errors) {
        LegacyScreen old = new LegacyScreen("miscellaneous", "Miscellaneous", null, List.of(),
                List.of(new LegacyScreen.Part(null, ScreenView.Layout.LIST,
                        (conf, sel) -> conf.getMiscellaneous(),
                        item -> ((br.remoto.core.simulation.setup.MiscellaneousVO) item).getProperty(),
                        List.of(Field.number("Value", null, "value")))),
                (conf, sel, items) -> {
                    conf.setChangedConfiguration(true);
                    conf.setMiscellaneous(new ArrayList<>(items.get(0)));
                    for (String p : new String[]{"afAxonRefractoryPeriod", "mnAxonRefractoryPeriod",
                            "mnSomaRefractoryPeriod", "inRcSomaRefractoryPeriod", "inIaSomaRefractoryPeriod",
                            "inIbSomaRefractoryPeriod", "gIISomaRefractoryPeriod"}) {
                        if (conf.getMiscellaneous(p) < br.remoto.core.simulation.ReMoto.minRefractoryPeriod) {
                            conf.setMiscellaneous(p, br.remoto.core.simulation.ReMoto.minRefractoryPeriod);
                        }
                    }
                    if (conf.getMiscellaneous("gammaCa") < 0) {
                        conf.setMiscellaneous("gammaCa", 0);
                    } else if (conf.getMiscellaneous("gammaCa") > 1) {
                        conf.setMiscellaneous("gammaCa", 1);
                    }
                },
                List.of());
        br.remoto.core.simulation.setup.Configuration conf = editor.configuration();
        Map<String, String> form = new LinkedHashMap<>();
        for (ScreenView.Section section : old.view(conf, Map.of()).sections()) {
            for (ScreenView.Row row : section.rows()) {
                for (ScreenView.Cell cell : row.cells()) {
                    k++;
                    form.put(cell.name(), changed(cell, k));
                }
            }
        }
        errors.addAll(old.apply(conf, Map.of(), form).stream().map(e -> "miscellaneous: " + e).toList());
        return k;
    }

    /**
     * A tela "Biomechanical Elements" do original, refeita no lugar em que ela ficava no menu (antes
     * de Joint), com os dois campos que tinha (02/12/2026). O modelo de articulação foi para a tela
     * Joint e o de músculo já estava também em Muscle Units; percorrida assim, a edição grava o
     * mesmo que antes, e os hashes de referência não mudam.
     */
    private static int oldBiomechanicalElements(LegacyEditor editor, int k, List<String> errors) {
        LegacyScreen old = new LegacyScreen("biomechanicalElements", "Biomechanical Elements", null, List.of(),
                List.of(new LegacyScreen.Part(null, ScreenView.Layout.MATRIX, (conf, sel) -> List.of(conf),
                        item -> "Value", List.of(LegacyScreens.jointModel(), LegacyScreens.muscleModel()))),
                (conf, sel, items) -> { },
                List.of());
        br.remoto.core.simulation.setup.Configuration conf = editor.configuration();
        Map<String, String> form = new LinkedHashMap<>();
        for (ScreenView.Section section : old.view(conf, Map.of()).sections()) {
            for (ScreenView.Row row : section.rows()) {
                for (ScreenView.Cell cell : row.cells()) {
                    k++;
                    form.put(cell.name(), changed(cell, k));
                }
            }
        }
        errors.addAll(old.apply(conf, Map.of(), form).stream().map(e -> "biomechanicalElements: " + e).toList());
        return k;
    }

    /**
     * A tela "Electromyogram", refeita depois de Musculotendon, onde ficava, com as partes e a
     * numeração de então (03/12/2026). Os campos dela estão hoje em Muscle and EMG, onde a edição os
     * pula; percorrida assim, a edição grava o mesmo que antes. As constantes de Miscellaneous que
     * ela tinha eram puladas e ficam de fora.
     */
    private static int oldElectromyogram(LegacyEditor editor, int k, List<String> errors) {
        br.remoto.core.simulation.setup.Configuration conf = editor.configuration();
        LegacyScreen old = new LegacyScreen("emg", "Electromyogram", null,
                List.of(new LegacyScreen.SelectorDef("pool", "Muscle",
                        c -> LegacyScreens.options(LegacyScreens.pools(c, true, false)),
                        br.remoto.core.simulation.ReMoto.SOL)),
                List.of(new LegacyScreen.Part(null, ScreenView.Layout.MATRIX, (c, sel) -> List.of(c),
                                item -> "Value", List.of(LegacyScreens.emgModel(), LegacyScreens.muDistribution())),
                        new LegacyScreen.Part("Model parameters", ScreenView.Layout.MATRIX,
                                (c, sel) -> c.getMotorUnitTypes(sel.get("pool")),
                                item -> ((br.remoto.core.simulation.setup.MotorUnitVO) item).getType(),
                                List.of(Field.number("MUAP scale factor (A MUAP)", "mV", "ampEMG1", "ampEMG2"),
                                        Field.number("MUAP duration factor (λ MUAP)", "ms", "lambdaEMG1", "lambdaEMG2")))),
                (c, sel, items) -> c.setEMGParameters(items.get(1)),
                List.of());
        ScreenView first = old.view(conf, Map.of());
        List<Map<String, String>> selections = new ArrayList<>();
        selections.add(Map.of());
        ScreenView.Selector s0 = first.selectors().get(0);
        for (Field.Option o : s0.options()) {
            selections.add(Map.of(s0.name(), o.value()));
        }
        for (Map<String, String> selection : selections) {
            ScreenView view = old.view(conf, selection);
            Map<String, String> sel = new LinkedHashMap<>();
            view.selectors().forEach(s -> sel.put(s.name(), s.selected()));
            Map<String, String> form = new LinkedHashMap<>();
            for (ScreenView.Section section : view.sections()) {
                for (ScreenView.Row row : section.rows()) {
                    for (ScreenView.Cell cell : row.cells()) {
                        k++;
                        form.put(cell.name(), changed(cell, k));
                    }
                }
            }
            errors.addAll(old.apply(conf, sel, form).stream().map(e -> "emg" + sel + ": " + e).toList());
        }
        return k;
    }

    private static String changed(ScreenView.Cell cell, int k) {
        return changed(cell, k, false);
    }

    /** With {@code later}, the square signal of the nerves is left out: their list has it after the reference (#225). */
    private static String changed(ScreenView.Cell cell, int k, boolean later) {
        String v = cell.value();
        return switch (cell.kind()) {
            case NUMBER -> v == null || v.isBlank() ? v
                    : String.valueOf(Double.parseDouble(v) * (1 + 0.01 * (k % 7)) + 0.001 * (k % 3));
            case INTEGER -> v == null || v.isBlank() ? v : String.valueOf(Long.parseLong(v) + (k % 3));
            case BOOLEAN -> {
                boolean b = "true".equals(v);
                yield (k % 5 == 0) ? (b ? null : "true") : (b ? "true" : null);
            }
            case CHOICE -> {
                // a opção "imposed" do modelo de articulação é posterior à referência; a "—" é a
                // da escolha sem valor atual, que o editor passou a mostrar
                List<Field.Option> options = cell.options().stream()
                        .filter(o -> !br.remoto.core.simulation.ReMoto.imposedAngle.equals(o.value())
                                && !"series".equals(o.value()) && !Field.KEEP.equals(o.value())
                                && !(later && br.remoto.core.simulation.ReMoto.square.equals(o.value())))
                        .toList();
                yield options.isEmpty() || k % 4 != 0 ? v : options.get(k % options.size()).value();
            }
            default -> v == null ? "" : v + (k % 2 == 0 ? " (editado)" : "");
        };
    }

    /** SHA-256 das tabelas (em ordem de nome, sem a data da gravação), dos settings, da duração e do passo. */
    @SuppressWarnings("unchecked")
    static String hash(LegacyEditor.Saved saved) throws Exception {
        // the editor writes the rule of the persistent calcium current since issue #222, and the original program, which
        // made the references, did not have it: "original" is what its files mean, and any other value stays in the hash
        Map<String, Object> map = LegacyJson.toMap(saved.config());
        Map<String, Object> tables = new TreeMap<>((Map<String, Object>) map.get("tables"));
        Map<String, Object> configuration = MAPPER.convertValue(tables.get("CONFIGURATION"), LinkedHashMap.class);
        int date = ((List<String>) configuration.get("columns")).indexOf("DT_CONFIGURATION");
        for (Object row : (List<Object>) configuration.get("rows")) {
            ((List<Object>) row).set(date, "*");
        }
        tables.put("CONFIGURATION", configuration);
        Map<String, Object> settings = new LinkedHashMap<>((Map<String, Object>) map.get("settings"));
        settings.remove("persistentCalcium", "original");
        String text = MAPPER.writeValueAsString(tables) + "\n" + MAPPER.writeValueAsString(settings)
                + "\n" + saved.durationMs() + " " + saved.stepMs();
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    static String hash(LegacyConfig config, double durationMs, double stepMs) throws Exception {
        LegacyEditor editor = LegacyEditor.open(config, durationMs, stepMs);
        List<String> errors = edit(editor);
        if (!errors.isEmpty()) {
            throw new AssertionError("erros de validação: " + errors);
        }
        return hash(editor.save());
    }

    /** Uma tela nova no menu precisa de lugar no percurso acima, senão a referência não a cobre. */
    private static void assertMenu(List<LegacyScreens.MenuItem> all, List<String> order) {
        List<String> ids = all.stream().map(LegacyScreens.MenuItem::id).sorted().toList();
        if (!ids.equals(order.stream().sorted().toList())) {
            throw new AssertionError("telas do menu " + ids + " fora do percurso " + order);
        }
    }

}
