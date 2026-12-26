package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A new scenario, which starts as a copy of a public one, with the choices of today written in it (issue #222).
 *
 * <p>The choice is the rule of the persistent calcium current of the pulse membrane. A file that does not have it
 * means {@link PersistentCalcium#ORIGINAL}, wherever it is read, and always will: that is what the files stored before
 * the choice existed have to go on meaning. So the default of a new scenario cannot be the meaning of its absence; it is
 * this value, {@link PersistentCalcium#SUSTAINED}, written in the copy.
 *
 * <p>Writing it changes no result. The rule counts only with the pulse membrane and a neuromodulation level above 0,
 * and a scenario that has both and no rule gets the one it was running with.
 */
public final class NewScenario {

    private static final String RULE = "persistentCalcium";

    private NewScenario() {
    }

    /** {@code origin} with the rule written in its settings, or {@code origin} itself when it already has one. */
    public static Scenario from(Scenario origin) {
        Map<String, Object> legacy = origin.legacy();
        if (legacy == null || !Scenario.ENGINE_LEGACY.equals(origin.engineOrDefault())) {
            return origin;
        }
        Map<String, Object> settings = new LinkedHashMap<>();
        if (legacy.get("settings") instanceof Map<?, ?> stored) {
            stored.forEach((key, value) -> settings.put(String.valueOf(key), value));
        }
        if (settings.get(RULE) != null) {
            return origin;
        }
        settings.put(RULE, (runsTheOriginalCurrent(legacy) ? PersistentCalcium.ORIGINAL : PersistentCalcium.SUSTAINED).code());
        Map<String, Object> written = new LinkedHashMap<>(legacy);
        written.put("settings", settings);
        return new Scenario(origin.id(), origin.name(), origin.description(), origin.schemaVersion(), origin.seed(),
                origin.durationMs(), origin.stepMs(), origin.engine(), written);
    }

    /** Whether a scenario without the rule has the current on, by the rule of the original. */
    private static boolean runsTheOriginalCurrent(Map<String, Object> legacy) {
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(legacy));
        return ReMoto.mnModelPulse.equals(conf.getCdMotoneuronModel()) && conf.getMiscellaneous(ReMoto.gammaCa) > 0;
    }
}
