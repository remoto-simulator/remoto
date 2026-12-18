package br.remoto.core.protocol;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;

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
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.persistentSodium.SOL:S.too"))
                .hasMessageStartingWith("campo desconhecido no settings: too");
    }

    /**
     * The keys of a choice per muscle are known to the path, the acceleration of issue #118 among
     * them; a batch varies numbers, so the choice itself is made in the scenario.
     */
    @Test
    void theKeysOfAChoicePerMuscleAreKnown() {
        for (String key : new String[] {"hillAcceleration", "hillActivation", "muapModel"}) {
            assertThat(ScenarioParameter.parse("settings." + key + ".SOL").spec()).isEqualTo("settings." + key + ".SOL");
        }
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.hillAceleration.SOL"))
                .hasMessageStartingWith("campo desconhecido no settings: hillAceleration");
    }

    /** The entry is data, so it is checked against the scenario when the parameter is applied. */
    @Test
    void anEntryThatMatchesNothingInTheScenarioIsRefusedWhenApplied() throws Exception {
        Scenario scenario = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build()
                .readValue(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json").toFile(),
                        Scenario.class);

        assertThatThrownBy(() -> ScenarioParameter.parse("settings.tractStd.DT:CM_ex").apply(scenario, 2))
                .hasMessageStartingWith("DT:CM_ex não existe neste cenário");
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.nerveStimulus.PTM.pulseWidth").apply(scenario, 2))
                .hasMessageStartingWith("PTM não existe neste cenário");
        ScenarioParameter tract = ScenarioParameter.parse("settings.tractStd.DT:CM_ext");
        assertThat(String.valueOf(tract.read(tract.apply(scenario, 2)))).isEqualTo("2.0");
        ScenarioParameter sodium = ScenarioParameter.parse("settings.persistentSodium.SOL:FR.to");
        assertThat(String.valueOf(sodium.read(sodium.apply(scenario, 0.8)))).isEqualTo("0.8");
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.persistentSodium.SOL:Ia.to").apply(scenario, 2))
                .hasMessageStartingWith("SOL:Ia não existe neste cenário");
        ScenarioParameter activation = ScenarioParameter.parse("settings.slowPotassiumActivation.SOL:FF.from");
        assertThat(String.valueOf(activation.read(activation.apply(scenario, 40)))).isEqualTo("40.0");
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.slowPotassiumActivation.SOL:FF.too"))
                .isInstanceOf(IllegalArgumentException.class);
        ScenarioParameter loss = ScenarioParameter.parse("settings.motoneuronLoss.SOL");
        assertThat(String.valueOf(loss.read(loss.apply(scenario, 0.2)))).isEqualTo("0.2");
        assertThatThrownBy(() -> ScenarioParameter.parse("settings.motoneuronLoss.SOLL").apply(scenario, 0.2))
                .hasMessageStartingWith("SOLL não existe neste cenário");
        ScenarioParameter reinnervation = ScenarioParameter.parse("settings.reinnervation.SOL");
        assertThat(String.valueOf(reinnervation.read(reinnervation.apply(scenario, 0.5)))).isEqualTo("0.5");
        ScenarioParameter afferentLoss = ScenarioParameter.parse("settings.afferentLoss.SOL:Ia");
        assertThat(String.valueOf(afferentLoss.read(afferentLoss.apply(scenario, 0.3)))).isEqualTo("0.3");
        ScenarioParameter modulation = ScenarioParameter.parse("settings.persistentModulation.SOL");
        assertThat(String.valueOf(modulation.read(modulation.apply(scenario, 1.5)))).isEqualTo("1.5");
        ScenarioParameter velocity = ScenarioParameter.parse("settings.axonVelocityDistribution.SOL.mean");
        assertThat(String.valueOf(velocity.read(velocity.apply(scenario, 20)))).isEqualTo("20.0");
        // a protocol may go through subjects (issue #123)
        ScenarioParameter subject = ScenarioParameter.parse("settings.subjectSeed");
        assertThat(String.valueOf(subject.read(subject.apply(scenario, 3)))).isEqualTo("3.0");
        // and through temperatures (issue #124)
        ScenarioParameter skin = ScenarioParameter.parse("settings.skinTemperature");
        assertThat(String.valueOf(skin.read(skin.apply(scenario, 28)))).isEqualTo("28.0");
        // and through the velocity in a stretch of the axons (issue #126)
        ScenarioParameter stretch = ScenarioParameter.parse("settings.axonSegment.SOL.velocityFactor");
        assertThat(String.valueOf(stretch.read(stretch.apply(scenario, 0.5)))).isEqualTo("0.5");
    }

    @Test
    void theNamesTheEngineReadsAreAccepted() {
        for (String spec : new String[] {"settings.gammaDynamic", "settings.nerveStimulus.PTN.pulseWidth",
                "settings.jointAngleSignal.amp", "settings.tractStd.DT:CM_ext", "settings.percentageOfMVC",
                "settings.persistentSodium.SOL:FR.from", "settings.slowPotassiumActivation.SOL:S.to",
                "settings.motoneuronLoss.SOL", "settings.reinnervation.SOL", "settings.presynapticInhibition.Ia>SOL.gain",
                "settings.persistentModulation.SOL", "settings.afferentLoss.SOL:Ia",
                "settings.axonVelocityDistribution.SOL.sd", "settings.axonVelocityDistribution.SOL:Ia.max",
                "settings.subjectSeed", "settings.skinTemperature", "settings.nerveStimulus.PTN.temperature",
                "settings.axonSegment.SOL.from", "settings.axonSegment.SOL.velocityFactor"}) {
            assertThat(ScenarioParameter.parse(spec).spec()).isEqualTo(spec);
        }
    }
}
