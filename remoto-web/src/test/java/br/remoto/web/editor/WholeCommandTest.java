package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which tracts get the note that their axons stand for the whole descending command (issue #239). It pins the rule on the
 * files of the profile and of the public scenarios, because a saved scenario has no name of a profile to be asked for, and a
 * rule on the number of axons alone would also mark legacy scenarios.
 */
class WholeCommandTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    /** From this version on, the profile gives the tracts more axons than the direct connections. */
    private static final int FIRST_VERSION = 3;

    static Stream<Path> profiles() throws IOException {
        return Files.list(SCENARIOS.resolve("calibrated/profiles")).filter(p -> p.toString().endsWith(".profile.json")).sorted();
    }

    /** A new version of the profile has to be recognized too: it fails here if its axons or its marks change. */
    @ParameterizedTest
    @MethodSource("profiles")
    void theProfileIsRecognizedFromVersionThreeOn(Path file) {
        Map<?, ?> profile = new JsonCodec().read(file, Map.class);
        LegacyConfig config = with(config("legacy-force-variability"), "tractSizeWeight",
                ((Map<?, ?>) profile.get("settings")).get("tractSizeWeight"));
        for (Object change : (List<?>) profile.get("tables")) {
            Map<?, ?> where = (Map<?, ?>) ((Map<?, ?>) change).get("where");
            if ("DT".equals(where.get("CD_NUCLEUS"))) {
                config = axons(config, (String) where.get("CD_NEURON_TYPE"),
                        ((Number) ((Map<?, ?>) ((Map<?, ?>) change).get("set")).get("QUANTITY")).intValue());
            }
        }
        List<String> expected = ((Number) profile.get("version")).intValue() < FIRST_VERSION ? List.of() : List.of("CM_ext", "CM_flex");
        assertThat(WholeCommand.tracts(config)).as("the tracts with the note in a scenario with %s", file.getFileName())
                .containsExactlyElementsOf(expected);
    }

    /** Today none has it: they use version 1, or no profile. When one moves to version 3 the note comes with it. */
    @Test
    void aPublicScenarioHasTheNoteOnlyWithThatVersion() {
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(Path.of("target"), SCENARIOS), new JsonCodec());
        Map<String, PublicScenarioCatalog.Origin> origins = catalog.origins();
        List<String> wrong = new ArrayList<>();
        for (Scenario s : catalog.list()) {
            PublicScenarioCatalog.Origin origin = origins.get(s.id());
            boolean expected = origin != null && origin.model() != null && origin.model().version() >= FIRST_VERSION;
            if (WholeCommand.tracts(LegacyJson.toConfig(s.legacy())).isEmpty() == expected) {
                wrong.add(s.id());
            }
        }
        assertThat(wrong).as("public scenarios whose note does not agree with the version of the profile they use").isEmpty();
    }

    /** The scenario of a user: the number of axons alone marks nothing, and the calibrated one may have another number. */
    @Test
    void theNumberOfAxonsAloneIsNotEnough() {
        LegacyConfig legacy = config("legacy-command-20-hz");
        assertThat(WholeCommand.tracts(axons(legacy, "CM_ext", 1200))).as("a legacy scenario with the 1200 axons of the profile").isEmpty();

        LegacyConfig calibrated = config("maximal-contraction-triceps");
        assertThat(WholeCommand.tracts(axons(calibrated, "CM_ext", 1000))).as("300 axons on each motoneuron").containsExactly("CM_ext");
        assertThat(WholeCommand.tracts(axons(calibrated, "CM_ext", 466))).as("139.8 axons, no more than the direct ones").isEmpty();
        assertThat(WholeCommand.tracts(axons(calibrated, "CM_ext", 467))).as("140.1 axons").containsExactly("CM_ext");
        assertThat(WholeCommand.tracts(axons(calibrated, "RBE_ext", 5000))).as("an indirect tract has the right name already").isEmpty();
    }

    private static LegacyConfig config(String id) {
        return LegacyJson.toConfig(new JsonCodec().read(SCENARIOS.resolve(id + ".json"), Scenario.class).legacy());
    }

    private static LegacyConfig with(LegacyConfig config, String setting, Object value) {
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.put(setting, value);
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }

    private static LegacyConfig axons(LegacyConfig config, String tract, int axons) {
        LegacyConfig.Table types = config.tables().get("NEURON_TYPE");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : types.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if (tract.equals(row.get(types.columns().indexOf("CD_NEURON_TYPE")))) {
                copy.set(types.columns().indexOf("QUANTITY"), axons);
            }
            rows.add(copy);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("NEURON_TYPE", new LegacyConfig.Table(types.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }
}
