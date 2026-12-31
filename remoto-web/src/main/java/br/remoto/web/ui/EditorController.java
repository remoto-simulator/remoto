package br.remoto.web.ui;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.core.text.Texts;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.engine.legacy.TractTrainsCsv;
import br.remoto.core.engine.legacy.LegacySettings;
import br.remoto.web.editor.Field;
import br.remoto.web.editor.LegacyEditor;
import br.remoto.web.editor.LegacyScreens;
import br.remoto.web.editor.ParameterHelp;
import br.remoto.web.editor.ScreenView;
import br.remoto.storage.StaleWriteException;
import br.remoto.storage.Versioned;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.storage.run.RunManifest;
import br.remoto.web.i18n.Messages;
import br.remoto.web.security.Caller;
import br.remoto.web.sim.InvalidScenarioException;
import br.remoto.web.sim.QuotaExceededException;
import br.remoto.web.sim.SimulationService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * The scenario editor on the model of the old site: a side menu with the same screens (Structure,
 * Parameters, Stimulation...) and the same fields. It only edits scenarios of the user; public
 * scenarios are copied first ("Copy").
 */
@Controller
@RequestMapping("/editor/{id}")
class EditorController {

    static final String GENERAL = "general";
    /** The page with every parameter ({@link br.remoto.web.editor.AllParameters}), saved by {@link AllParametersController}. */
    static final String ALL = "all";
    /** The Descending Commands screen, where the spike trains of a tract are imported (issue #138). */
    static final String INPUT = "input";
    private static final String SELECTION_PREFIX = "sel.";
    /** Parameters of the URL that are not selectors of a screen. */
    private static final java.util.Set<String> NOT_SELECTORS = java.util.Set.of(
            "screen", "saved", "erro", "etag", "name", "description", "seed", "subjectSeed", "durationMs", "stepMs",
            "_csrf", "lang");

    private final ScenarioRepository scenarios;
    private final SimulationService simulations;
    private final ScenarioTexts texts;

    EditorController(ScenarioRepository scenarios, SimulationService simulations, ScenarioTexts texts) {
        this.scenarios = scenarios;
        this.simulations = simulations;
        this.texts = texts;
    }

    @GetMapping
    String edit(Caller caller, @PathVariable String id,
                @RequestParam(defaultValue = GENERAL) String screen,
                @RequestParam Map<String, String> params, Model model) {
        Versioned<Scenario> current = find(caller, id);
        fill(model, current, screen, selection(params), List.of(), null);
        model.addAttribute("saved", params.containsKey("saved"));
        return "editor";
    }

    @PostMapping
    String save(Caller caller, @PathVariable String id, @RequestParam Map<String, String> form,
                Model model, RedirectAttributes redirect) {
        Versioned<Scenario> current = find(caller, id);
        String screen = form.getOrDefault("screen", GENERAL);
        Map<String, String> selection = selection(form);
        String etag = form.get("etag");
        Scenario scenario = current.value();
        List<String> errors = new ArrayList<>();
        Scenario updated;
        List<String> adjusted = List.of();

        if (GENERAL.equals(screen)) {
            updated = general(scenario, texts.ownDescription(scenario), form, errors);
        } else {
            requireLegacy(scenario);
            LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()),
                    scenario.durationMs(), scenario.stepMs());
            // the fields refused are marked on the page, which brings the first into view (issue #72, S28)
            java.util.Set<String> refused = new java.util.HashSet<>();
            errors.addAll(editor.apply(screen, selection, form, refused));
            model.addAttribute("recusados", refused);
            updated = null;
            if (errors.isEmpty()) {
                LegacyEditor.Saved saved = editor.save();
                updated = new Scenario(scenario.id(), scenario.name(), scenario.description(),
                        scenario.schemaVersion(), scenario.seed(), saved.durationMs(), saved.stepMs(),
                        scenario.engine(), LegacyJson.toMap(saved.config()));
                adjusted = adjustments(scenario, screen, selection, form, saved);
            }
        }
        if (updated != null) {
            errors.addAll(inEditorTerms(ScenarioValidator.validate(updated), scenario, updated, screen));
        }
        if (!errors.isEmpty()) {
            fill(model, current, screen, selection, errors, form);
            return "editor";
        }
        try {
            scenarios.update(caller.id(), updated, etag);
        } catch (StaleWriteException e) {
            // the conflict message asks for the edits again, on top of the values now stored
            fill(model, find(caller, id), screen, selection, List.of(Messages.msg("editor.conflict")), null);
            return "editor";
        } catch (QuotaExceededException e) {
            // the area is full: the form comes back as typed, with the message of the quota (issue
            // #72, S36), instead of the error page that lost every value
            fill(model, current, screen, selection, List.of(e.getMessage()), form);
            return "editor";
        }
        redirect.addAttribute("screen", screen);
        selection.forEach(redirect::addAttribute);
        redirect.addAttribute("saved", "1");
        // the screen saved comes back in the language it was saved in, whatever the cookie says now
        redirect.addAttribute("lang", org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage());
        redirect.addFlashAttribute("adjusted", adjusted);
        return "redirect:/editor/" + id;
    }

    /**
     * What the save stored differently from what was posted, one line per value.
     *
     * <p>The handlers of the original screens limit values (a quantity above the maximum, a fraction
     * of the MVC above 1), round integers and lengthen the simulation when a nerve stops after it.
     * The page answered only "Saved.", and the person went on believing the scenario held what they
     * typed (interface risk 4). Each value is matched by the label of its item and field, not by its
     * position: a list ordered by an edited field (the compartment of a synapse) puts the same item
     * in another row after the save.
     */
    /** The cell's label, preceded by the title of the group it is in, when the list has groups. */
    private static String labelInGroup(String group, ScreenView.Cell cell) {
        return group == null || group.isBlank() ? cell.label() : group + " — " + cell.label();
    }
    static List<String> adjustments(Scenario before, String screen, Map<String, String> selection,
                                    Map<String, String> form, LegacyEditor.Saved saved) {
        List<String> out = adjustedValues(before, screen, selection, form, saved);
        if (saved.durationMs() != before.durationMs() && !"start".equals(screen)) {
            out.add(Messages.msg("editor.adjusted.duration", Field.formatNumber(before.durationMs()),
                    Field.formatNumber(saved.durationMs())));
        }
        return out;
    }

    /** The values of {@link #adjustments}, without the duration, which no field of the screen has. */
    static List<String> adjustedValues(Scenario before, String screen, Map<String, String> selection,
                                       Map<String, String> form, LegacyEditor.Saved saved) {
        ScreenView posted = LegacyEditor.open(LegacyJson.toConfig(before.legacy()), before.durationMs(),
                before.stepMs()).withTractNamesOf(saved.config()).view(screen, selection);
        ScreenView stored = LegacyEditor.open(saved.config(), saved.durationMs(), saved.stepMs())
                .view(screen, selection);
        Map<String, ScreenView.Cell> byLabel = new LinkedHashMap<>();
        java.util.Set<String> repeated = new java.util.HashSet<>();
        // A cell is known by its label inside its group: the Neural Elements screen repeats
        // "S — Quantity" in every pool and names the pool in the group title (01/12/2026). Keyed by
        // the label alone, a repeated one was skipped, and a quantity limited to 1000 was saved
        // without the page saying so.
        for (ScreenView.Section section : stored.sections()) {
            String group = null;
            for (ScreenView.Row row : section.rows()) {
                if (row.header()) {
                    group = row.label();
                }
                for (ScreenView.Cell cell : row.cells()) {
                    String key = labelInGroup(group, cell);
                    if (byLabel.put(key, cell) != null) {
                        repeated.add(key);
                    }
                }
            }
        }
        List<String> out = new ArrayList<>();
        for (ScreenView.Section section : posted.sections()) {
            String group = null;
            for (ScreenView.Row row : section.rows()) {
                if (row.header()) {
                    group = row.label();
                }
                for (ScreenView.Cell cell : row.cells()) {
                    String key = labelInGroup(group, cell);
                    ScreenView.Cell after = byLabel.get(key);
                    if (after == null || repeated.contains(key)) {
                        continue;
                    }
                    String typed;
                    String kept;
                    if (cell.kind() == Field.Kind.BOOLEAN) {
                        typed = Boolean.toString(form.containsKey(cell.name()));
                        kept = Boolean.toString(after.checked());
                    } else {
                        typed = form.get(cell.name());
                        if (typed == null || Field.KEEP.equals(typed)) {
                            continue;
                        }
                        typed = typed.trim();
                        kept = cell.kind() == Field.Kind.CHOICE ? after.selected() : after.value();
                        boolean number = cell.kind() == Field.Kind.NUMBER || cell.kind() == Field.Kind.INTEGER;
                        if (cell.name().endsWith(".distanceScale") || number && typed.isEmpty()) {
                            // a factor applied once on saving and not kept (the size of the person): the
                            // distances it changed are reported, not the factor; and a number left empty,
                            // which the screen accepts only for a field with a default, is that default
                            continue;
                        }
                        if (number && !sameValue(cell.kind(), typed, kept)
                                && (kept.isEmpty() || cell.name().endsWith(".nodeTemperature"))) {
                            // a value the screen does not keep: the temperature of the nodes under
                            // another axon threshold, which the field shows at its default again
                            out.add(Messages.msg("editor.adjusted.cleared", key, typed));
                            continue;
                        }
                    }
                    if (!sameValue(cell.kind(), typed, kept)) {
                        out.add(Messages.msg("editor.adjusted.value", key, typed, kept));
                    }
                }
            }
        }
        return out;
    }

    private static boolean sameValue(Field.Kind kind, String typed, String kept) {
        if (kind == Field.Kind.NUMBER || kind == Field.Kind.INTEGER) {
            try {
                return Double.parseDouble(typed.replace(',', '.')) == Double.parseDouble(kept);
            } catch (NumberFormatException e) {
                return typed.equals(kept);
            }
        }
        return typed.equals(kept);
    }

    /**
     * Gives a descending tract the spike trains of a CSV file, one spike per line {@code axon,time_ms}
     * (issue #138), read by the rules of {@code Scenario.set_tract_trains} of pyremoto
     * ({@link TractTrainsCsv}): the tract gets one axon per train, and the scenario is saved. A file
     * that breaks a rule is refused with the line that broke it, and the scenario stays as it was.
     * Both answers go back to the screen, at the card of the import, by a redirect: a page answered
     * here would stay at this address, where its links (the other language) and a reload fail.
     *
     * @param axons the number of axons of the tract, blank for the highest axon of the file plus one
     */
    @PostMapping(path = "/trains", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    String importTrains(Caller caller, @PathVariable String id, @RequestParam(defaultValue = "") String tract,
                        @RequestParam(required = false) MultipartFile file,
                        @RequestParam(defaultValue = "") String axons, @RequestParam(required = false) String etag,
                        RedirectAttributes redirect) throws IOException {
        Scenario scenario = find(caller, id).value();
        requireLegacy(scenario);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(),
                scenario.stepMs());
        LegacyEditor.Tract chosen = editor.tracts().stream().filter(t -> t.key().equals(tract)).findFirst()
                .orElse(null);
        String refused = null;
        Integer count = null;
        if (chosen == null) {
            refused = Messages.msg("editor.tractTrains.noTract", tract);
        } else if (file == null || file.isEmpty()) {
            refused = Messages.msg("editor.tractTrains.noFile");
        } else if (!axons.isBlank()) {
            try {
                count = Integer.valueOf(axons.strip());
            } catch (NumberFormatException e) {
                refused = Messages.msg("editor.tractTrains.axons", TractTrainsCsv.MAX_AXONS);
            }
        }
        double[][] trains = null;
        if (refused == null) {
            try (Reader in = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)) {
                trains = TractTrainsCsv.read(in, count);
            } catch (IllegalArgumentException e) {
                refused = Messages.msg("editor.tractTrains.refused", file.getOriginalFilename(), e.getMessage());
            }
        }
        List<String> errors = new ArrayList<>();
        int before = 0;
        if (refused != null) {
            errors.add(refused);
        } else {
            before = editor.importTrains(tract, trains);
            LegacyEditor.Saved saved = editor.save();
            // the name of a tract goes by its number of axons, now that of its trains: the messages say the one the screen will show
            chosen = editor.withTractNamesOf(saved.config()).tracts().stream().filter(t -> t.key().equals(tract)).findFirst()
                    .orElseThrow();
            errors.addAll(store(caller, scenario, saved, etag, "editor.tractTrains.conflict"));
        }
        redirect.addAttribute("screen", INPUT);
        redirect.addAttribute("lang", org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage());
        if (!errors.isEmpty()) {
            redirect.addFlashAttribute("trainErrors", errors);
            return "redirect:/editor/" + id + "#trens";
        }
        int spikes = TractTrainsCsv.spikes(trains);
        List<String> notes = new ArrayList<>();
        if (before != trains.length) {
            notes.add(Messages.msg("editor.tractTrains.axonsChanged", chosen.label(), before, trains.length));
        }
        int after = TractTrainsCsv.after(trains, scenario.durationMs());
        if (after > 0) {
            notes.add(Messages.msg("editor.tractTrains.after", after, spikes, Field.formatNumber(scenario.durationMs())));
        }
        if (!chosen.active()) {
            notes.add(Messages.msg("editor.tractTrains.inactive", chosen.label()));
        }
        redirect.addFlashAttribute("importedTrains", Messages.msg("editor.tractTrains.imported", chosen.label(),
                trains.length, spikes, file.getOriginalFilename()));
        redirect.addFlashAttribute("trainNotes", notes);
        return "redirect:/editor/" + id + "#trens";
    }

    /** Saves a tract with its trains changed; what kept it from being saved, or nothing. */
    private List<String> store(Caller caller, Scenario scenario, LegacyEditor.Saved saved, String etag, String conflict)
            throws IOException {
        Scenario updated = new Scenario(scenario.id(), scenario.name(), scenario.description(), scenario.schemaVersion(),
                scenario.seed(), saved.durationMs(), saved.stepMs(), scenario.engine(),
                LegacyJson.toMap(saved.config()));
        List<String> errors = new ArrayList<>(inEditorTerms(ScenarioValidator.validate(updated), scenario, updated, INPUT));
        if (errors.isEmpty()) {
            try {
                scenarios.update(caller.id(), updated, etag);
            } catch (StaleWriteException e) {
                errors.add(Messages.msg(conflict));
            } catch (QuotaExceededException e) {
                errors.add(e.getMessage());
            }
        }
        return errors;
    }

    /**
     * Takes the imported spike trains out of a tract and saves the scenario (issue #275). The card of the tract asks for it, says
     * first that the trains leave the scenario and links their download; the answer goes back to that card.
     */
    @PostMapping("/trains/remove")
    String removeTrains(Caller caller, @PathVariable String id, @RequestParam String tract,
                        @RequestParam(required = false) String etag, RedirectAttributes redirect) throws IOException {
        Scenario scenario = find(caller, id).value();
        requireLegacy(scenario);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(),
                scenario.stepMs());
        int trains = editor.removeTrains(tract);
        List<LegacyEditor.Tract> tracts = editor.tracts();
        int index = 0;
        while (!tracts.get(index).key().equals(tract)) {
            index++;
        }
        List<String> errors = trains == 0 ? List.of(Messages.msg("editor.tractTrains.none", tracts.get(index).label()))
                : store(caller, scenario, editor.save(), etag, "editor.tracts.remove.conflict");
        redirect.addAttribute("screen", INPUT);
        redirect.addAttribute("lang", org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage());
        redirect.addFlashAttribute("removedFrom", tract);
        if (errors.isEmpty()) {
            redirect.addFlashAttribute("removedTrains", Messages.msg("editor.tracts.removed", tracts.get(index).label(), trains));
        } else {
            redirect.addFlashAttribute("removeErrors", errors);
        }
        return "redirect:/editor/" + id + "#trato-" + index;
    }

    /**
     * The rate of each tract with the values of the form as they are typed, for the cards of Descending Commands (issue
     * #246). Nothing is saved. It is asked here, and not computed in the page, so that there is one rule for the rate of a
     * command. The rates are of what a save would store, which is not always what is typed: a mean ISI is kept in whole ms.
     * Empty when a value of the form would be refused.
     */
    @PostMapping("/tract-commands")
    @org.springframework.web.bind.annotation.ResponseBody
    List<LegacyEditor.TractCommand> tractCommands(Caller caller, @PathVariable String id, @RequestParam Map<String, String> form) {
        Scenario scenario = find(caller, id).value();
        requireLegacy(scenario);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs());
        if (!editor.apply(INPUT, Map.of(), form).isEmpty()) {
            return List.of();
        }
        LegacyEditor.Saved saved = editor.save();
        return LegacyEditor.open(saved.config(), saved.durationMs(), saved.stepMs()).tractCommands();
    }

    /**
     * The spike trains of a tract as a CSV file that the import above, and pyremoto, read back as the
     * same trains (issue #138).
     */
    @GetMapping("/trains.csv")
    ResponseEntity<byte[]> downloadTrains(Caller caller, @PathVariable String id, @RequestParam String tract) {
        Scenario scenario = find(caller, id).value();
        requireLegacy(scenario);
        double[][] trains = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(),
                scenario.stepMs()).trains(tract);
        if (trains == null) {
            throw new NoSuchElementException(Messages.msg("editor.tractTrains.none", tract));
        }
        String type = tract.substring(tract.indexOf(':') + 1).replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("spike-trains-" + type + ".csv").build().toString())
                .body(TractTrainsCsv.write(trains).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param repetitions how many runs, each with a seed (issue #76): one is a run on its own, and
     *                    more is a batch of repetitions, which opens on the page of the batch
     * @param choice      whether the form has the boxes of what to save ({@link SavedOutputs})
     * @param saved       the boxes that are ticked
     */
    @PostMapping("/run")
    String run(Caller caller, @PathVariable String id,
               @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int repetitions,
               @RequestParam(defaultValue = "false") boolean choice,
               @RequestParam(required = false) List<String> saved,
               RedirectAttributes redirect) {
        Scenario scenario = find(caller, id).value();
        try {
            Set<OutputGroup> leftOut = SavedOutputs.leftOut(choice, saved, Set.of());
            if (repetitions != 1) {
                List<RunManifest> batch = simulations.submitBatch(caller.id(), caller.origin(), scenario, repetitions,
                        leftOut);
                return "redirect:/batches/" + batch.get(0).batchId();
            }
            RunManifest m = simulations.submit(caller.id(), caller.origin(), scenario, leftOut);
            return "redirect:/?run=" + m.runId();
        } catch (QuotaExceededException | InvalidScenarioException | IllegalArgumentException e) {
            redirect.addAttribute("erro", e.getMessage());
            return "redirect:/editor/" + id;
        }
    }

    /**
     * @param typed the refused form, shown again instead of the stored values; {@code null} shows the
     *              stored scenario. A refused save used to re-render from the stored scenario, and
     *              every value typed in the same form was lost to fix one (interface risk 6).
     */
    private void fill(Model model, Versioned<Scenario> current, String screen, Map<String, String> selection,
                      List<String> errors, Map<String, String> typed) {
        Scenario scenario = current.value();
        boolean legacy = Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault());
        boolean everything = legacy && ALL.equals(screen);
        if (!GENERAL.equals(screen) && !everything && (!legacy || LegacyScreens.find(screen).isEmpty())) {
            screen = GENERAL;
        } else if (!GENERAL.equals(screen) && !everything) {
            // an old name (muscleSpindle, biomechanicalElements) opens the screen of today with its
            // name, so that the menu marks the item and the figure of the screen shows
            screen = LegacyScreens.find(screen).orElseThrow().id();
        }
        model.addAttribute("scenario", scenario);
        // the notes of the dimmed fields, for the page to write them again as a choice changes
        model.addAttribute("idleMessages", br.remoto.web.editor.LegacyScreen.idleMessages());
        model.addAttribute("maxRepetitions", simulations.maxRepetitions());
        // the title of the page: a copy of a public scenario under the name the list gave it, in the
        // language of the page. The "Name" field of the General screen keeps the stored name.
        String shownName = texts.ownName(scenario.name());
        model.addAttribute("shownName", shownName);
        // what the figure of the structure fades: the elements this scenario leaves out
        model.addAttribute("ausentes", ModelPresence.absent(scenario));
        // and the arrows whose fiber is there but reaches nothing present: dashed
        model.addAttribute("semConexao", ModelPresence.unconnected(scenario));
        // and the muscle model, which its label names
        model.addAttribute("modeloMusculo", ModelPresence.muscleModel(scenario));
        if ("stimulation".equals(screen)) {
            Map<String, java.util.Set<String>> reach = ModelPresence.nerveReach(scenario);
            // "-" when the muscles of the nerve have neither: an empty attribute would be dropped
            model.addAttribute("alcanceCpn", reach.containsKey("CPN") ? String.join(" ", reach.get("CPN")) + " -" : null);
            model.addAttribute("alcancePtn", reach.containsKey("PTN") ? String.join(" ", reach.get("PTN")) + " -" : null);
        }
        if ("synapse".equals(screen)) {
            model.addAttribute("vias", SynapsePathways.of(scenario));
        }
        model.addAttribute("etag", current.etag());
        model.addAttribute("legacy", legacy);
        model.addAttribute("menu", legacy ? LegacyScreens.menu() : List.of());
        model.addAttribute("screen", screen);
        model.addAttribute("errors", errors);
        boolean again = typed != null && screen.equals(typed.get("screen"));
        model.addAttribute("generalName", again && typed.containsKey("name") ? typed.get("name") : scenario.name());
        // a copy that keeps the description of its public scenario shows it in the language of the
        // page, as the list does; posted back unchanged, the stored one stays (issue #73, G61)
        model.addAttribute("generalDescription",
                again && typed.containsKey("description") ? typed.get("description") : texts.ownDescription(scenario));
        // the Name field keeps the stored name, the English one of a copy, which is how the copy is
        // recognized; when the list shows it under another, the field says so
        model.addAttribute("copiedName", shownName != null && !shownName.equals(scenario.name()) ? shownName : null);
        model.addAttribute("generalSeed",
                again && typed.containsKey("seed") ? typed.get("seed") : Long.toString(scenario.seed()));
        model.addAttribute("generalSubjectSeed", again && typed.containsKey("subjectSeed")
                ? typed.get("subjectSeed") : subjectSeedText(scenario.legacy()));
        // a form shown again was not saved: the page must still count it as unsaved work
        model.addAttribute("unsaved", again);
        if (everything) {
            var all = br.remoto.web.editor.AllParameters.of(LegacyEditor.open(
                    LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs()));
            model.addAttribute("tudo", all);
            model.addAttribute("dicas", ParameterHelp.of(all.sections(), ParameterHelp.SEEDS));
        } else if (GENERAL.equals(screen)) {
            model.addAttribute("dicas", ParameterHelp.of(List.of(), ParameterHelp.SEEDS));
        } else {
            LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(),
                    scenario.stepMs());
            // a screen opened with no pool chosen opens on the one with something on in the scenario
            Map<String, String> shown = editor.shown(screen, selection);
            ScreenView view = editor.view(screen, shown, again ? typed : null);
            // the mark of the current follows the form as it is typed, by the rule of the server:
            // the page needs to know which types of the pool shown have cells
            view.selectors().stream().filter(s -> "pool".equals(s.name())).findFirst()
                    .ifPresent(s -> model.addAttribute("tiposPresentes",
                            String.join(" ", editor.presentTypes(s.selected()))));
            model.addAttribute("view", view);
            model.addAttribute("dicas", ParameterHelp.of(view.sections(), List.of()));
            if ("motoneuron".equals(screen)) {
                model.addAttribute("avisoCalcio", editor.calciumNotice(view));
            }
            // Descending Commands: the tracts the spike trains of a CSV file can go to (issue #138)
            if (INPUT.equals(screen)) {
                model.addAttribute("tratos", editor.tracts());
                model.addAttribute("cartoesTratos",
                        br.remoto.web.editor.TractCards.of(view, editor.tracts(), editor.tractCommands(),
                                editor.wholeCommand()));
                model.addAttribute("umTratoPorMusculo", editor.oneTractForEachMuscle());
                model.addAttribute("avisosTaxa", editor.tractRateNotices());
                model.addAttribute("taxaLimite", br.remoto.web.editor.TractRateNotice.LIMIT);
                model.addAttribute("maxEixos", TractTrainsCsv.MAX_AXONS);
                model.addAttribute("maxDisparos", TractTrainsCsv.MAX_SPIKES);
            }
            // Neural Elements as four cards (motoneurons, afferents, interneurons of each side),
            // over the same fields as the list
            if ("network".equals(screen) && !view.sections().isEmpty()) {
                model.addAttribute("cartoesRede",
                        br.remoto.web.editor.NetworkCards.of(view.sections().get(0), editor.networkKeys()));
            }
            // Synapses - connections in cards by origin, the descending tracts first, over the same
            // fields as the list
            if ("synapse".equals(screen) && !view.sections().isEmpty()) {
                Map<String, String> sel = new java.util.LinkedHashMap<>();
                view.selectors().forEach(s -> sel.put(s.name(), s.selected()));
                model.addAttribute("cartoesSinapse",
                        br.remoto.web.editor.SynapseCards.of(view.sections().get(0), editor.synapseKeys(sel)));
            }
        }
    }

    /**
     * The problems of the validator that a screen of the editor can cause, said with the names of
     * the screens instead of the fields of the JSON file ({@code name}, {@code durationMs/stepMs}),
     * which the API keeps (issue #72, S17 and S31). When the step count is passed on a screen other
     * than the duration one, it is the stop time of an active nerve that lengthened the simulation,
     * and the message says so: the screen where it appeared has no duration field.
     */
    static List<String> inEditorTerms(List<String> problems, Scenario before, Scenario updated,
                                      String screen) {
        String nameRequired = Texts.text("scenario.name.required", "name: required");
        String stepsMax = Texts.text("scenario.steps.max", "durationMs/stepMs: at most {0} steps per simulation",
                Long.toString(ScenarioValidator.MAX_STEPS));
        List<String> out = new ArrayList<>();
        for (String problem : problems) {
            if (problem.equals(nameRequired)) {
                out.add(Messages.msg("editor.scenario.name.required"));
            } else if (problem.equals(stepsMax) && !"start".equals(screen)
                    && updated.durationMs() > before.durationMs()) {
                out.add(Messages.msg("editor.scenario.steps.extended", Field.formatNumber(updated.durationMs()),
                        ScenarioValidator.MAX_STEPS, Field.formatNumber(updated.stepMs())));
            } else if (problem.equals(stepsMax)) {
                out.add(Messages.msg("editor.scenario.steps.max", ScenarioValidator.MAX_STEPS));
            } else {
                out.add(problem);
            }
        }
        return out;
    }

    /**
     * general.jsp ("Scenarios"): nome e descrição; aqui também a seed.
     *
     * @param shownDescription the description the screen showed ({@link ScenarioTexts#ownDescription});
     *                         posted back unchanged, the stored one is kept
     */
    static Scenario general(Scenario s, String shownDescription, Map<String, String> form,
                                    List<String> errors) {
        String name = form.getOrDefault("name", s.name()).trim();
        String description = form.getOrDefault("description", s.description());
        if (description != null && shownDescription != null && !shownDescription.equals(s.description())
                && description.strip().equals(shownDescription.strip())) {
            description = s.description();
        }
        long seed = s.seed();
        try {
            seed = Long.parseLong(form.getOrDefault("seed", Long.toString(s.seed())).trim());
        } catch (NumberFormatException e) {
            errors.add(Messages.msg("editor.seed.invalid"));
        }
        Map<String, Object> legacy = s.legacy();
        if (form.containsKey("subjectSeed") && legacy != null) {
            legacy = withSubjectSeed(legacy, form.get("subjectSeed").trim(), errors);
        }
        return new Scenario(s.id(), name, description, s.schemaVersion(), seed, s.durationMs(), s.stepMs(),
                s.engine(), legacy);
    }

    /** The largest seed of the subject, in magnitude, that a JSON number holds exactly: 2^53. */
    private static final long LARGEST_SUBJECT_SEED = 1L << 53;

    /** The seed of the subject stored in the settings (issue #123), as a whole number when it is one. */
    private static Object storedSubjectSeed(Map<String, Object> legacy) {
        Object raw = legacy != null && legacy.get("settings") instanceof Map<?, ?> settings
                ? settings.get(LegacySettings.SUBJECT_SEED) : null;
        if (raw instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())) {
            return n.longValue();
        }
        return raw;
    }

    /** The field Seed of the subject: the stored one, or empty without one. */
    static String subjectSeedText(Map<String, Object> legacy) {
        Object stored = storedSubjectSeed(legacy);
        return stored == null ? "" : String.valueOf(stored);
    }

    /**
     * The legacy part of a scenario with the seed of the subject typed on the Scenario screen (issue
     * #123): a whole number from -2^53 to 2^53 goes to {@code settings.subjectSeed}, and empty takes it
     * out, with the settings themselves when nothing else is left in them. A value equal to the stored
     * one leaves the part as it was, so saving the screen unchanged writes the same file.
     */
    static Map<String, Object> withSubjectSeed(Map<String, Object> legacy, String typed, List<String> errors) {
        Long value = null;
        if (!typed.isEmpty()) {
            try {
                value = Long.parseLong(typed);
            } catch (NumberFormatException e) {
                value = null;
            }
            if (value == null || value < -LARGEST_SUBJECT_SEED || value > LARGEST_SUBJECT_SEED) {
                errors.add(Messages.msg("editor.subjectSeed.invalid"));
                return legacy;
            }
        }
        if (java.util.Objects.equals(value, storedSubjectSeed(legacy))) {
            return legacy;
        }
        Map<String, Object> settings = new LinkedHashMap<>();
        if (legacy.get("settings") instanceof Map<?, ?> stored) {
            stored.forEach((k, v) -> settings.put(String.valueOf(k), v));
        }
        Map<String, Object> out = new LinkedHashMap<>(legacy);
        if (value == null) {
            settings.remove(LegacySettings.SUBJECT_SEED);
        } else {
            settings.put(LegacySettings.SUBJECT_SEED, value);
        }
        if (settings.isEmpty()) {
            out.remove("settings");
        } else {
            out.put("settings", settings);
        }
        return out;
    }

    private Versioned<Scenario> find(Caller caller, String id) {
        return scenarios.find(caller.id(), id)
                .orElseThrow(() -> new NoSuchElementException(Messages.msg("scenario.notFound")));
    }

    static void requireLegacy(Scenario scenario) {
        if (!Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault())) {
            throw new IllegalArgumentException("unknown engine: " + scenario.engine());
        }
    }

    /** Parameters "sel.pool" etc. of the request, or "pool" directly in the URL. */
    private static Map<String, String> selection(Map<String, String> params) {
        Map<String, String> selection = new LinkedHashMap<>();
        params.forEach((k, v) -> {
            if (k.startsWith(SELECTION_PREFIX)) {
                selection.put(k.substring(SELECTION_PREFIX.length()), v);
            } else if (k.matches("[A-Za-z]+") && !NOT_SELECTORS.contains(k)) {
                // selectors of the screen in the URL (pool, type, typePre...); the screen ignores those it does not know
                selection.putIfAbsent(k, v);
            }
        });
        return selection;
    }
}
