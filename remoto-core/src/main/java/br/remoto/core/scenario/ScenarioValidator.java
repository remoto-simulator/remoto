package br.remoto.core.scenario;

import br.remoto.core.text.Texts;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.engine.legacy.LegacySignalShapes;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** The rules a valid {@link Scenario} follows; returns messages instead of throwing. */
public final class ScenarioValidator {

    /** Limit of steps per simulation (protects the memory and CPU of the server). */
    public static final long MAX_STEPS = 2_000_000L;

    private ScenarioValidator() {
    }

    public static List<String> validate(Scenario s) {
        if (s == null) {
            return List.of(Texts.text("scenario.missing", "scenario missing"));
        }
        List<String> errors = new ArrayList<>();
        if (s.name() == null || s.name().isBlank()) {
            errors.add(Texts.text("scenario.name.required", "name: required"));
        }
        if (s.schemaVersion() != Scenario.CURRENT_SCHEMA_VERSION) {
            errors.add(Texts.text("scenario.schemaVersion", "schemaVersion: expected {0} (the file is of another "
                    + "version of the scenario format)", Integer.toString(Scenario.CURRENT_SCHEMA_VERSION)));
        }
        if (!(s.durationMs() > 0)) {
            errors.add(Texts.text("scenario.duration.positive", "durationMs: must be greater than zero"));
        }
        if (!(s.stepMs() > 0)) {
            errors.add(Texts.text("scenario.step.positive", "stepMs: must be greater than zero"));
        } else if (s.durationMs() > 0 && s.totalSteps() > MAX_STEPS) {
            errors.add(Texts.text("scenario.steps.max", "durationMs/stepMs: at most {0} steps per simulation", Long.toString(MAX_STEPS)));
        }
        String engine = s.engineOrDefault();
        if (!Scenario.KNOWN_ENGINES.contains(engine)) {
            errors.add(Texts.text("scenario.engine.unknown", "engine: unknown engine \"{0}\" (available: {1})", engine, knownEngines()));
        }
        if (Scenario.ENGINE_LEGACY.equals(engine) && (s.legacy() == null || s.legacy().isEmpty())) {
            errors.add(Texts.text("scenario.legacy.required", "legacy: required (the configuration of the model)"));
        } else if (Scenario.ENGINE_LEGACY.equals(engine)) {
            // names the engine would ignore without a word: tables, columns, keys of the settings, and the
            // values that are one of a few names, such as the model of the muscle
            errors.addAll(LegacyJson.problems(s.legacy()));
            // a triangle or trapezoid longer than its shape keeps falling below zero (LegacySignalShapes)
            try {
                LegacySignalShapes.problems(s).forEach(p -> errors.add("legacy: " + p));
            } catch (RuntimeException e) {
                // tables this check cannot read are already in the list, from LegacyJson.problems
            }
        }
        return List.copyOf(errors);
    }

    /** The known engines in alphabetical order, so that the error message does not vary between runs. */
    private static String knownEngines() {
        return String.join(", ", new TreeSet<>(Scenario.KNOWN_ENGINES));
    }
}
