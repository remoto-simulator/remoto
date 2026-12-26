package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.StaleWriteException;
import br.remoto.storage.Versioned;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.editor.AllParameters;
import br.remoto.web.editor.Field;
import br.remoto.web.editor.LegacyEditor;
import br.remoto.web.i18n.Messages;
import br.remoto.web.security.Caller;
import br.remoto.web.sim.QuotaExceededException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * The single save of the page with every parameter ({@link AllParameters}, issue #227): what changed, in
 * any block, is written at once or not at all.
 *
 * <p>The page sends only the values that changed, as JSON. A form with every field of a scenario has more
 * than the 1000 parameters that the server takes ({@code server.tomcat.max-parameter-count}), and a box
 * that is not ticked is not in a form, which is the same as not having been touched.
 */
@RestController
class AllParametersController {

    /** The fields of the scenario itself, which no screen of parameters has. */
    static final String SCENARIO = "scenario/";
    private static final List<String> OF_SCENARIO = List.of("name", "description", "seed", "subjectSeed");
    private static final String DURATION = "start/p0.i0.duration";
    private static final String STEP = "start/p0.i0.step";

    private final ScenarioRepository scenarios;
    private final ScenarioTexts texts;

    AllParametersController(ScenarioRepository scenarios, ScenarioTexts texts) {
        this.scenarios = scenarios;
        this.texts = texts;
    }

    /**
     * @param etag    the version of the scenario that the page was made from
     * @param changes the values changed, by the name of the field in the page
     * @param check   only to know which fields have no effect with these changes: nothing is written
     */
    record Request(String etag, Map<String, String> changes, boolean check) {
    }

    /** A value that was not accepted, and why. */
    record Refused(String field, String message) {
    }

    /**
     * @param saved    whether the scenario was written; when it was not, nothing of it changed
     * @param conflict the scenario stored is no longer the one that the page was made from
     * @param refused  the values not accepted
     * @param errors   what is wrong with the scenario as a whole, which is of no field
     * @param adjusted what was written differently from what was typed, one line for each value
     * @param idle     in a check, the fields without effect, with the place of the reason in {@code reasons}
     */
    record Answer(boolean saved, boolean conflict, List<Refused> refused, List<String> errors, List<String> adjusted,
                  Map<String, Integer> idle, List<String> reasons) {

        static Answer refused(Map<String, String> refused, List<String> errors) {
            return new Answer(false, false, refused.entrySet().stream()
                    .map(e -> new Refused(e.getKey(), e.getValue())).toList(), errors, List.of(), null, null);
        }

        static Answer changedElsewhere() {
            return new Answer(false, true, List.of(), List.of(), List.of(), null, null);
        }
    }

    @PostMapping(path = "/editor/{id}/all", consumes = MediaType.APPLICATION_JSON_VALUE)
    Answer save(Caller caller, @PathVariable String id, @RequestBody Request request) {
        Versioned<Scenario> current = scenarios.find(caller.id(), id)
                .orElseThrow(() -> new NoSuchElementException(Messages.msg("scenario.notFound")));
        Scenario scenario = current.value();
        EditorController.requireLegacy(scenario);
        // the names of the fields hold for the scenario that the page was made from, and for no other
        if (!current.etag().equals(request.etag())) {
            return Answer.changedElsewhere();
        }
        Map<String, String> changes = request.changes() == null ? Map.of() : request.changes();
        Map<String, String> refused = new LinkedHashMap<>();
        Edited edited = edit(scenario, changes, refused);
        if (request.check()) {
            return check(scenario, changes, refused, edited);
        }
        if (!refused.isEmpty()) {
            return Answer.refused(refused, List.of());
        }
        List<String> errors = EditorController.inEditorTerms(ScenarioValidator.validate(edited.scenario()), scenario,
                edited.scenario(), changes.containsKey(DURATION) || changes.containsKey(STEP) ? "start" : "all");
        if (!errors.isEmpty()) {
            return Answer.refused(Map.of(), errors);
        }
        try {
            scenarios.update(caller.id(), edited.scenario(), request.etag());
        } catch (StaleWriteException e) {
            return Answer.changedElsewhere();
        } catch (QuotaExceededException e) {
            return Answer.refused(Map.of(), List.of(e.getMessage()));
        }
        return new Answer(true, false, List.of(), List.of(), adjustments(scenario, changes, edited), null, null);
    }

    private static Answer check(Scenario scenario, Map<String, String> changes, Map<String, String> refused,
                                Edited edited) {
        Scenario tried = edited.scenario();
        if (!refused.isEmpty()) {
            // a value half typed says nothing about the others
            Map<String, String> valid = new LinkedHashMap<>(changes);
            valid.keySet().removeAll(refused.keySet());
            tried = editWithoutTexts(scenario, valid);
        }
        AllParameters read = AllParameters.of(open(tried));
        return new Answer(false, false, List.of(), List.of(), List.of(), read.idle(), read.reasons());
    }

    private record Edited(Scenario scenario, List<AllParameters.Applied> applied, LegacyEditor.Saved saved) {
    }

    private Edited edit(Scenario scenario, Map<String, String> changes, Map<String, String> refused) {
        Map<String, String> ofScreens = new LinkedHashMap<>(changes);
        Scenario edited = scenario;
        for (String field : OF_SCENARIO) {
            String typed = ofScreens.remove(SCENARIO + field);
            if (typed != null) {
                List<String> errors = new ArrayList<>();
                edited = EditorController.general(edited, texts.ownDescription(scenario), Map.of(field, typed), errors);
                errors.forEach(e -> refused.put(SCENARIO + field, e));
            }
        }
        return editScreens(edited, ofScreens, refused);
    }

    private static Edited editScreens(Scenario scenario, Map<String, String> changes, Map<String, String> refused) {
        LegacyEditor editor = open(scenario);
        List<AllParameters.Applied> applied = AllParameters.apply(editor, changes, refused);
        if (!refused.isEmpty()) {
            return new Edited(scenario, applied, null);
        }
        LegacyEditor.Saved saved = editor.save();
        return new Edited(new Scenario(scenario.id(), scenario.name(), scenario.description(), scenario.schemaVersion(),
                scenario.seed(), saved.durationMs(), saved.stepMs(), scenario.engine(),
                LegacyJson.toMap(saved.config())), applied, saved);
    }

    /** The name, the description and the seeds have no say in which fields count. */
    private static Scenario editWithoutTexts(Scenario scenario, Map<String, String> changes) {
        changes.keySet().removeIf(name -> name.startsWith(SCENARIO));
        return editScreens(scenario, changes, new LinkedHashMap<>()).scenario();
    }

    /** What was written differently from what was typed, as the screens say it, with the pool it is of. */
    private static List<String> adjustments(Scenario before, Map<String, String> changes, Edited edited) {
        List<String> out = new ArrayList<>();
        for (AllParameters.Applied a : edited.applied()) {
            EditorController.adjustedValues(before, a.screen(), a.chosen(), a.form(), edited.saved())
                    .forEach(line -> out.add(a.where().isEmpty() ? line : a.where() + ": " + line));
        }
        if (edited.applied().stream().anyMatch(a -> a.screen().equals("network"))) {
            // the neuron recorded follows the number of neurons, by default or when there are fewer than its number
            Map<String, String> now = new LinkedHashMap<>();
            AllParameters.of(open(edited.scenario())).recorded().forEach(c -> now.put(c.name(), c.value()));
            AllParameters.of(open(before)).recorded().stream()
                    .filter(c -> !changes.containsKey(c.name()) && !c.value().equals(now.get(c.name())))
                    .forEach(c -> out.add(Messages.msg("editor.all.adjusted.recorded", c.label(), c.value(), now.get(c.name()))));
        }
        if (!changes.containsKey(DURATION) && edited.saved().durationMs() != before.durationMs()) {
            out.add(Messages.msg("editor.adjusted.duration", Field.formatNumber(before.durationMs()),
                    Field.formatNumber(edited.saved().durationMs())));
        }
        return out;
    }

    private static LegacyEditor open(Scenario scenario) {
        return LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs());
    }
}
