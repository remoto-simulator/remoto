package br.remoto.core.engine.legacy;

import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The twitch of Raikova and Aladjov is stored with the scenario once someone sets it. The tables
 * have no column for it, and until it had a place in the settings a value typed on its screen was
 * gone on saving.
 */
class RaikovaTwitchStoreTest {

    private static LegacyDatabase db;

    @BeforeAll
    static void open() {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
    }

    @AfterAll
    static void close() {
        db.close();
    }

    private static MotorUnitVO slowSoleus(Configuration conf) {
        for (Object o : conf.getMotorunitsTypes()) {
            MotorUnitVO mu = (MotorUnitVO) o;
            if ("SOL".equals(mu.getCdNucleus()) && "S".equals(mu.getType())) {
                return mu;
            }
        }
        throw new IllegalStateException("no slow units of the soleus");
    }

    @Test
    void aScenarioNobodyChangedStoresNoTwitch() {
        LegacyConfig original = db.export(17);

        LegacyConfig stored = LegacyConfigurations.store(LegacyConfigurations.load(original), original);

        assertThat(stored.settings()).as("saving without editing must not write the twitch of Raikova and"
                + " Aladjov: written, it would stop following the second-order twitch of every scenario that is"
                + " merely opened and saved").doesNotContainKey(LegacySettings.MOTOR_UNIT_RAIKOVA);
    }

    @Test
    void aChangedTwitchIsStoredAndComesBack() {
        LegacyConfig original = db.export(17);
        Configuration conf = LegacyConfigurations.load(original);
        slowSoleus(conf).setHalfRelaxationTimeRaikova1(123);

        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        @SuppressWarnings("unchecked")
        Map<String, Object> twitches = (Map<String, Object>) stored.settings().get(LegacySettings.MOTOR_UNIT_RAIKOVA);
        assertThat(twitches).as("only the type that was changed is written: the others must go on following"
                + " the second-order twitch").containsOnlyKeys("SOL:S");
        MotorUnitVO back = slowSoleus(LegacyConfigurations.load(stored));
        assertThat(back.getHalfRelaxationTimeRaikova1())
                .as("the half relaxation time typed for the slow units of the soleus, after saving and reopening:"
                        + " if it is the constant of the code again, the save lost it").isEqualTo(123);

        LegacyConfig again = LegacyConfigurations.store(LegacyConfigurations.load(stored), stored);
        assertThat(again.settings().get(LegacySettings.MOTOR_UNIT_RAIKOVA))
                .as("a stored twitch stays stored when the scenario is saved again without editing")
                .isEqualTo(stored.settings().get(LegacySettings.MOTOR_UNIT_RAIKOVA));
    }

    @Test
    void thePeakFollowsTheSecondOrderTwitchUntilItIsSet() {
        LegacyConfig original = db.export(17);
        Configuration conf = LegacyConfigurations.load(original);
        MotorUnitVO slow = slowSoleus(conf);
        slow.setTwitchTension1(slow.getTwitchTension1() * 2);

        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings()).as("changing the second-order twitch is not setting the one of Raikova"
                + " and Aladjov").doesNotContainKey(LegacySettings.MOTOR_UNIT_RAIKOVA);
        MotorUnitVO back = slowSoleus(LegacyConfigurations.load(stored));
        assertThat(List.of(back.getTwitchTension1Raikova()))
                .as("the peak of the Raikova-Aladjov twitch of a type nobody set is the peak of the second-order"
                        + " twitch, as the original loader has it: changing that one must still move this one")
                .containsExactly(back.getTwitchTension1());
    }
}
