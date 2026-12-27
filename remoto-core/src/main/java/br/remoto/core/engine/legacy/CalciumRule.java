package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;

import java.util.Map;

/**
 * Whether a scenario runs the persistent calcium current by the rule of the original program, whose result depends on the
 * integration step (issues #222 and #226): the pulse membrane, a neuromodulation level above 0, which turns the current on, and
 * the rule {@link PersistentCalcium#ORIGINAL}, written or by the absence of the setting.
 *
 * <p>The Motoneurons screen says so in a notice of its own, {@code CalciumNotice}, which follows the fields before the save.
 */
public final class CalciumRule {

    private CalciumRule() {
    }

    public static boolean runsTheOriginal(Scenario scenario) {
        return Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault()) && scenario.legacy() != null
                && runsTheOriginal(scenario.legacy());
    }

    static boolean runsTheOriginal(Map<String, Object> legacy) {
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(legacy));
        return ReMoto.mnModelPulse.equals(conf.getCdMotoneuronModel()) && conf.getMiscellaneous(ReMoto.gammaCa) > 0
                && PersistentCalcium.ORIGINAL.code().equals(conf.getPersistentCalcium());
    }
}
