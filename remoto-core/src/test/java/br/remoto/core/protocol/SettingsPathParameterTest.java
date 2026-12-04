package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A batch parameter on the settings creates its path when the path is missing, so a misspelled
 * name used to run every point of the batch with the default and report a flat curve. The names
 * are now those the engine reads; the data in the path (a nerve, a "nucleus:type") stays free.
 */
class SettingsPathParameterTest {

    @Test
    void aMisspelledKeyOfTheSettingsIsRefused() {
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.gammaDinamic"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("campo desconhecido no settings: gammaDinamic em settings.gammaDinamic");
    }

    @Test
    void aMisspelledFieldOfANerveStimulusOrOfASignalIsRefused() {
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.nerveStimulus.PTN.pulseWidht"))
                .hasMessageStartingWith("campo desconhecido no settings: pulseWidht");
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.jointAngleSignal.ampl"))
                .hasMessageStartingWith("campo desconhecido no settings: ampl");
    }

    @Test
    void theNamesTheEngineReadsAreAccepted() {
        for (String spec : new String[] {"settings.gammaDynamic", "settings.nerveStimulus.PTN.pulseWidth",
                "settings.jointAngleSignal.amp", "settings.tractStd.DT:CM_ext", "settings.percentageOfMVC"}) {
            assertThat(ScenarioParameter.parse(spec).spec()).isEqualTo(spec);
        }
    }
}
