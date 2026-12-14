package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.core.text.Texts;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.web.editor.Field;
import br.remoto.web.editor.LegacyEditor;
import br.remoto.web.editor.LegacyScreens;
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
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Editor de cenários no modelo do site antigo: menu lateral com as mesmas telas (Structure,
 * Parameters, Stimulation...) e os mesmos campos. Só edita cenários do próprio usuário;
 * cenários públicos são copiados antes ("Copiar").
 */
@Controller
@RequestMapping("/editor/{id}")
class EditorController {

    static final String GENERAL = "general";
    private static final String SELECTION_PREFIX = "sel.";
    /** Parâmetros da URL que não são seletores de tela. */
    private static final java.util.Set<String> NOT_SELECTORS = java.util.Set.of(
            "screen", "saved", "erro", "etag", "name", "description", "seed", "durationMs", "stepMs", "_csrf",
            "lang");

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
        ScreenView posted = LegacyEditor.open(LegacyJson.toConfig(before.legacy()), before.durationMs(),
                before.stepMs()).view(screen, selection);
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
                    }
                    if (!sameValue(cell.kind(), typed, kept)) {
                        out.add(Messages.msg("editor.adjusted.value", key, typed, kept));
                    }
                }
            }
        }
        if (saved.durationMs() != before.durationMs() && !"start".equals(screen)) {
            out.add(Messages.msg("editor.adjusted.duration", Field.formatNumber(before.durationMs()),
                    Field.formatNumber(saved.durationMs())));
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
     * @param repetitions how many runs, each with a seed (issue #76): one is a run on its own, and
     *                    more is a batch of repetitions, which opens on the page of the batch
     */
    @PostMapping("/run")
    String run(Caller caller, @PathVariable String id,
               @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int repetitions,
               RedirectAttributes redirect) {
        Scenario scenario = find(caller, id).value();
        try {
            if (repetitions != 1) {
                List<RunManifest> batch = simulations.submitBatch(caller.id(), caller.origin(), scenario, repetitions);
                return "redirect:/batches/" + batch.get(0).batchId();
            }
            RunManifest m = simulations.submit(caller.id(), caller.origin(), scenario);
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
        if (!GENERAL.equals(screen) && (!legacy || LegacyScreens.find(screen).isEmpty())) {
            screen = GENERAL;
        } else if (!GENERAL.equals(screen)) {
            // um nome antigo (muscleSpindle, biomechanicalElements) abre a tela de hoje com o nome
            // dela, para o menu marcar o item e a figura da tela aparecer
            screen = LegacyScreens.find(screen).orElseThrow().id();
        }
        model.addAttribute("scenario", scenario);
        // the notes of the dimmed fields, for the page to write them again as a choice changes
        model.addAttribute("idleMessages", br.remoto.web.editor.LegacyScreen.idleMessages());
        model.addAttribute("maxRepetitions", simulations.maxRepetitions());
        // the title of the page: a copy of a public scenario under the name the list gave it, in the
        // language of the page. The "Name" field of the General screen keeps the stored name.
        model.addAttribute("shownName", texts.ownName(scenario.name()));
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
        String shownName = texts.ownName(scenario.name());
        model.addAttribute("copiedName", shownName != null && !shownName.equals(scenario.name()) ? shownName : null);
        model.addAttribute("generalSeed",
                again && typed.containsKey("seed") ? typed.get("seed") : Long.toString(scenario.seed()));
        // a form shown again was not saved: the page must still count it as unsaved work
        model.addAttribute("unsaved", again);
        if (!GENERAL.equals(screen)) {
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
        String nameRequired = Texts.text("scenario.name.required", "name: obrigatório");
        String stepsMax = Texts.text("scenario.steps.max", "durationMs/stepMs: no máximo {0} passos por simulação",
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
    private static Scenario general(Scenario s, String shownDescription, Map<String, String> form,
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
        return new Scenario(s.id(), name, description, s.schemaVersion(), seed, s.durationMs(), s.stepMs(),
                s.engine(), s.legacy());
    }

    private Versioned<Scenario> find(Caller caller, String id) {
        return scenarios.find(caller.id(), id)
                .orElseThrow(() -> new NoSuchElementException(Messages.msg("scenario.notFound")));
    }

    private static void requireLegacy(Scenario scenario) {
        if (!Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault())) {
            throw new IllegalArgumentException("motor desconhecido: " + scenario.engine());
        }
    }

    /** Parâmetros "sel.pool" etc. da requisição, ou "pool" direto na URL. */
    private static Map<String, String> selection(Map<String, String> params) {
        Map<String, String> selection = new LinkedHashMap<>();
        params.forEach((k, v) -> {
            if (k.startsWith(SELECTION_PREFIX)) {
                selection.put(k.substring(SELECTION_PREFIX.length()), v);
            } else if (k.matches("[A-Za-z]+") && !NOT_SELECTORS.contains(k)) {
                // seletores da tela na URL (pool, type, typePre...); a tela ignora os que não conhece
                selection.putIfAbsent(k, v);
            }
        });
        return selection;
    }
}
