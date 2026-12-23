package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The synapses from the descending tracts to the Renshaw cells (issue #78, engine {@code trc1}).
 *
 * <p>Every public scenario has six lines of them in the table of synapses ({@code CONDUCTANCE_TYPE}):
 * {@code TR CM_ext-IN RC}, {@code TR RBE_ext-IN RC}, {@code TR RBI_ext-IN RC} and the three
 * {@code _flex} ones, all turned off. Up to ReMoto 4.3 the engine never built them, whatever the
 * line said: {@code SynapsesFactory} gave the Renshaw cells only the motoneurons of their pool and
 * their own noise. Since 4.4 a line that is on is built like the tracts over the other interneurons.
 *
 * <p>Two things are checked. Turned on, the six lines change what the engine computes, which they
 * did not before. Off, they change nothing: the new loop draws a random number only for a line that
 * is on, so a scenario with them off draws the same numbers as before; that half is the one the
 * golden masters of the public scenarios hold, since all of them have the six lines off.
 *
 * <p>The values of the lines (gmax 600 nS and E +70 mV for CM and RBE, 500 nS and −16 mV for RBI,
 * 75% connectivity) are those of the original table, provisional until the authors of the model
 * check them; the editor says so on the screen of the synapses.
 */
class TractToRenshawTest {

    /** Long enough for the tracts and the Renshaw cells of the complete model to fire. */
    private static final double SHORT_RUN_MS = 100;

    private static final Predicate<String> TRACT_TO_RENSHAW = type -> type.startsWith("TR ") && type.endsWith("-IN RC");

    @Test
    void theSynapsesFromTheTractsToTheRenshawCellsCountWhenTurnedOn() throws Exception {
        LegacyConfig original = completeModel();
        assertThat(lines(original, TRACT_TO_RENSHAW))
                .as("the six lines from the tracts to the Renshaw cells, off in the scenario")
                .hasSize(6)
                .allSatisfy(row -> assertThat(((Number) row.get(column(original, "ACTIVE"))).intValue()).isZero());

        Map<String, String> before = run(original);
        Map<String, String> turnedOn = run(with(original, TRACT_TO_RENSHAW, "ACTIVE", 1));

        assertThat(before).isNotEmpty();
        assertThat(changed(before, turnedOn))
                .as("outputs that moved when the six lines from the tracts to the Renshaw cells were turned on")
                .isNotEmpty();
    }

    @Test
    void turnedOnWithNoConnectivityTheyChangeNothing() throws Exception {
        LegacyConfig original = completeModel();
        LegacyConfig on = with(original, TRACT_TO_RENSHAW, "ACTIVE", 1);

        assertThat(changed(run(original), run(with(on, TRACT_TO_RENSHAW, "CONNECTIVITY", 0))))
                .as("a line that is on but connects no cell builds nothing and draws no random number,"
                        + " so nothing moves")
                .isEmpty();
    }

    // ----------------------------------------------------------------- support

    private static LegacyConfig completeModel() throws Exception {
        Scenario base = new JsonCodec().fromBytes(
                Files.readAllBytes(scenariosDir().resolve("legacy-full-model.json")), Scenario.class);
        return LegacyJson.toConfig(base.legacy());
    }

    private static Map<String, String> run(LegacyConfig config) throws Exception {
        Scenario base = new JsonCodec().fromBytes(
                Files.readAllBytes(scenariosDir().resolve("legacy-full-model.json")), Scenario.class);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), SHORT_RUN_MS,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r.outputs;
    }

    private static List<String> changed(Map<String, String> a, Map<String, String> b) {
        java.util.Set<String> names = new java.util.TreeSet<>(a.keySet());
        names.addAll(b.keySet());
        return names.stream().filter(n -> !java.util.Objects.equals(a.get(n), b.get(n))).toList();
    }

    private static int column(LegacyConfig config, String name) {
        return config.tables().get("CONDUCTANCE_TYPE").columns().indexOf(name);
    }

    private static List<List<Object>> lines(LegacyConfig config, Predicate<String> which) {
        LegacyConfig.Table t = config.tables().get("CONDUCTANCE_TYPE");
        int type = t.columns().indexOf("CD_CONDUCTANCE_TYPE");
        return t.rows().stream().filter(row -> which.test((String) row.get(type))).toList();
    }

    /**
     * The configuration with {@code column} set to {@code value} on the lines that {@code which}
     * chooses; a null value adds 1 to the number that is there.
     */
    private static LegacyConfig with(LegacyConfig config, Predicate<String> which, String column, Object value) {
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        LegacyConfig.Table t = tables.get("CONDUCTANCE_TYPE");
        int type = t.columns().indexOf("CD_CONDUCTANCE_TYPE");
        int at = t.columns().indexOf(column);
        List<List<Object>> rows = new ArrayList<>();
        int set = 0;
        for (List<Object> row : t.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if (which.test((String) copy.get(type))) {
                copy.set(at, value != null ? value : ((Number) copy.get(at)).doubleValue() + 1);
                set++;
            }
            rows.add(copy);
        }
        assertThat(set).as("lines changed").isPositive();
        tables.put("CONDUCTANCE_TYPE", new LegacyConfig.Table(t.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }

    private static Path scenariosDir() {
        return Path.of(System.getProperty("remoto.legacy.db")).getParent().getParent().resolve("scenarios");
    }
}
