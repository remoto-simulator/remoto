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

    private static MotorUnitVO unit(Configuration conf, String nucleus, String type) {
        for (Object o : conf.getMotorunitsTypes()) {
            MotorUnitVO mu = (MotorUnitVO) o;
            if (nucleus.equals(mu.getCdNucleus()) && type.equals(mu.getType())) {
                return mu;
            }
        }
        throw new IllegalStateException("no " + nucleus + ":" + type);
    }

    /**
     * ReMoto_AIDP gives the gastrocnemii the saturation of Raikova of the tibialis anterior, and
     * the code here has constants of its own for them; the six scenarios of issue #85 carry those
     * of the Fortran in four numbers after the six of the twitch.
     */
    @Test
    void theSaturationAfterTheTwitchSetsTheConstantsOfTheType() {
        LegacyConfig original = db.export(24);
        Map<String, Object> settings = new java.util.LinkedHashMap<>(
                original.settings() == null ? Map.of() : original.settings());
        settings.put(LegacySettings.MOTOR_UNIT_RAIKOVA, Map.of(
                "MG:FF", List.of(1.7, 1.7, 55.0, 25.0, 115.0, 65.0, 0.25, 0.25, 8.0386, 8.0386)));
        LegacyConfig withSaturation = new LegacyConfig(original.format(), original.idConfiguration(),
                original.tables(), settings);

        Configuration plain = LegacyConfigurations.load(original);
        Configuration conf = LegacyConfigurations.load(withSaturation);

        MotorUnitVO fast = unit(conf, "MG", "FF");
        assertThat(List.of(fast.getbRaikova1(), fast.getbRaikova2(), fast.gettwTetRaikova1(), fast.gettwTetRaikova2()))
                .as("the four numbers after the twitch are the b and the twitch-tetanus ratio of Raikova of the"
                        + " type: if they are the constants of the code, the key was read only in part")
                .containsExactly(0.25, 0.25, 8.0386, 8.0386);
        MotorUnitVO slow = unit(conf, "MG", "S");
        MotorUnitVO slowPlain = unit(plain, "MG", "S");
        assertThat(List.of(slow.getbRaikova1(), slow.gettwTetRaikova1()))
                .as("a type the key does not name keeps the constants of the code")
                .containsExactly(slowPlain.getbRaikova1(), slowPlain.gettwTetRaikova1());

        LegacyConfig stored = LegacyConfigurations.store(conf, withSaturation);
        @SuppressWarnings("unchecked")
        Map<String, Object> twitches = (Map<String, Object>) stored.settings().get(LegacySettings.MOTOR_UNIT_RAIKOVA);
        assertThat(twitches.get("MG:FF"))
                .as("a stored saturation stays stored when the scenario is saved again without editing")
                .isEqualTo(List.of(1.7, 1.7, 55.0, 25.0, 115.0, 65.0, 0.25, 0.25, 8.0386, 8.0386));
    }

    @Test
    void aChangedSaturationIsStoredAfterTheTwitchAndAnUnchangedOneIsNot() {
        LegacyConfig original = db.export(17);
        Configuration conf = LegacyConfigurations.load(original);
        slowSoleus(conf).setbRaikova1(0.5);
        MotorUnitVO fast = unit(conf, "SOL", "FR");
        fast.setHalfRelaxationTimeRaikova1(fast.getHalfRelaxationTimeRaikova1() + 1);

        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        @SuppressWarnings("unchecked")
        Map<String, Object> twitches = (Map<String, Object>) stored.settings().get(LegacySettings.MOTOR_UNIT_RAIKOVA);
        assertThat((List<?>) twitches.get("SOL:S")).as("a changed b of Raikova is written after the six numbers"
                + " of the twitch").hasSize(10).element(6).isEqualTo(0.5);
        assertThat((List<?>) twitches.get("SOL:FR")).as("a type whose saturation nobody changed keeps the six"
                + " numbers it had before the saturation had a place").hasSize(6);
        assertThat(slowSoleus(LegacyConfigurations.load(stored)).getbRaikova1())
                .as("the b typed for the slow units of the soleus, after saving and reopening").isEqualTo(0.5);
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
