package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.web.results.ResultLabels;
import br.remoto.web.results.ResultMenu;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which tracts have axons that stand for the whole descending command (issue #239), and which of them have the name that says
 * it, with their muscles (issue #274), or the note. It pins the rule on the files of the profile and of the public scenarios,
 * because a saved scenario has no name of a profile to be asked for, and a rule on the number of axons alone would also mark
 * legacy scenarios.
 */
class WholeCommandTest {

    private static final String TRICEPS = "Descending command of the triceps surae (CM_ext)";
    private static final String TIBIALIS = "Descending command of the tibialis anterior (CM_flex)";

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
        assertThat(WholeCommand.tracts(config)).as("the whole command in a scenario with %s", file.getFileName())
                .containsExactlyElementsOf(expected);
        assertThat(WholeCommand.names(config)).as("their names").isEqualTo(expected.isEmpty() ? Map.of()
                : Map.of("CM_ext", TRICEPS, "CM_flex", TIBIALIS));
    }

    /**
     * A calibrated scenario has it from version 3 on, and one still on version 1, or on no profile, does not. A failure of the
     * second list means a tract with that many axons and with muscles that no name says: it is shown with the note.
     */
    @Test
    void aPublicScenarioHasTheNameOnlyWithThatVersion() {
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(Path.of("target"), SCENARIOS), new JsonCodec());
        Map<String, PublicScenarioCatalog.Origin> origins = catalog.origins();
        List<String> wrong = new ArrayList<>();
        List<String> withoutName = new ArrayList<>();
        for (Scenario s : catalog.list()) {
            PublicScenarioCatalog.Origin origin = origins.get(s.id());
            boolean expected = origin != null && origin.model() != null && origin.model().version() >= FIRST_VERSION;
            if (WholeCommand.tracts(LegacyJson.toConfig(s.legacy())).isEmpty() == expected) {
                wrong.add(s.id());
            }
            if (!WholeCommand.noted(LegacyJson.toConfig(s.legacy())).isEmpty()) {
                withoutName.add(s.id());
            }
        }
        assertThat(wrong).as("public scenarios whose name does not agree with the version of the profile they use").isEmpty();
        assertThat(withoutName).as("public scenarios with a tract that reaches a muscle out of its name").isEmpty();
    }

    /** The scenario of a user: the number of axons alone marks nothing, and the calibrated one may have another number. */
    @Test
    void theNumberOfAxonsAloneIsNotEnough() {
        LegacyConfig legacy = config("legacy-command-20-hz");
        assertThat(WholeCommand.tracts(axons(legacy, "CM_ext", 1200))).as("a legacy scenario with the 1200 axons of the profile").isEmpty();

        LegacyConfig calibrated = triceps("maximal-contraction-triceps");
        assertThat(WholeCommand.tracts(axons(calibrated, "CM_ext", 1000))).as("300 axons on each motoneuron").containsExactly("CM_ext");
        assertThat(WholeCommand.tracts(axons(calibrated, "CM_ext", 466))).as("139.8 axons, no more than the direct ones").isEmpty();
        assertThat(WholeCommand.tracts(axons(calibrated, "CM_ext", 467))).as("140.1 axons").containsExactly("CM_ext");
        assertThat(WholeCommand.tracts(axons(axons(calibrated, "CM_ext", 400), "RBE_ext", 5000))).as("an indirect tract to the three muscles has the right name already").isEmpty();
    }

    /** The soleus is part of the group: the name does not change when the synapses of the gastrocnemii are turned off. */
    @Test
    void theNameStaysWhereOnlyTheSoleusIsConnected() {
        LegacyConfig config = off(axons(triceps("maximal-contraction-triceps"), "CM_ext", 1200), "CM_ext", Set.of("MG", "LG"));
        assertThat(poolsOf(config, "CM_ext")).containsExactly("SOL");
        assertThat(WholeCommand.names(config)).isEqualTo(Map.of("CM_ext", TRICEPS));
        assertThat(WholeCommand.noted(config)).isEmpty();
    }

    /** The scenarios of the coherence: the name says the one muscle that each tract reaches, in the indirect ones too. */
    @Test
    void whereEachMuscleHasATractOfItsOwnTheNameSaysTheMuscle() {
        String id = "coherence-triceps-30-mvc-noise";
        LegacyConfig config = oneEach(id);
        assertThat(poolsOf(config, "CM_ext")).as(id).containsExactly("SOL");
        assertThat(poolsOf(config, "RBE_ext")).as(id).containsExactly("MG");
        assertThat(poolsOf(config, "RBI_ext")).as(id).containsExactly("LG");
        assertThat(WholeCommand.names(config)).as(id).isEqualTo(Map.of("CM_ext", "Descending command of the soleus (CM_ext)",
                "RBE_ext", "Descending command of the medial gastrocnemius (ExcINs_ext)",
                "RBI_ext", "Descending command of the lateral gastrocnemius (InhINs_ext)"));
        assertThat(WholeCommand.noted(config)).as(id).isEmpty();
        assertThat(WholeCommand.oneForEachMuscle(config)).as(id).isTrue();
        LegacyConfig unmarked = with(config, "tractSizeWeight", Map.of());
        assertThat(WholeCommand.names(unmarked)).as("%s without the mark of the profile", id).isEmpty();
        assertThat(WholeCommand.oneForEachMuscle(unmarked)).as("%s without the mark of the profile", id).isFalse();
        // with the two gastrocnemii exchanged the names follow the synapses, and not the codes
        assertThat(WholeCommand.names(exchanged(oneEach("coherence-triceps-30-mvc-noise"), "RBE_ext", "RBI_ext")))
                .containsEntry("RBE_ext", "Descending command of the lateral gastrocnemius (ExcINs_ext)")
                .containsEntry("RBI_ext", "Descending command of the medial gastrocnemius (InhINs_ext)");
    }

    /** Neither the group nor one muscle would be right: CM_ext has the note, and an indirect tract the name of the original alone. */
    @Test
    void whereTheMusclesAreSharedInAnotherWayTheNameOfTheOriginalStays() {
        LegacyConfig noLateral = off(oneEach("coherence-triceps-30-mvc-noise"), "RBI_ext", Set.of("LG"));
        assertThat(WholeCommand.names(noLateral)).as("no tract to the lateral gastrocnemius").isEmpty();
        assertThat(WholeCommand.noted(noLateral)).containsExactly("CM_ext");
        assertThat(WholeCommand.oneForEachMuscle(noLateral)).isFalse();

        LegacyConfig group = axons(axons(triceps("maximal-contraction-triceps"), "CM_ext", 1200), "RBE_ext", 1200);
        assertThat(WholeCommand.names(group)).as("CM_ext to the three muscles, and an indirect tract").isEqualTo(Map.of("CM_ext", TRICEPS));
        assertThat(WholeCommand.oneForEachMuscle(group)).isFalse();
    }

    /** The name of the soleus is right, and the sentence that each muscle has a tract of its own would not be (issue #276). */
    @Test
    void whereTheGastrocnemiiShareATractNotEachMuscleHasItsOwn() {
        LegacyConfig shared = shared(oneEach("coherence-triceps-30-mvc-noise"), "RBI_ext", "RBE_ext");
        assertThat(poolsOf(shared, "RBE_ext")).containsExactly("LG", "MG");
        assertThat(WholeCommand.names(shared)).isEqualTo(Map.of("CM_ext", "Descending command of the soleus (CM_ext)"));
        assertThat(WholeCommand.oneForEachMuscle(shared)).isFalse();
    }

    /**
     * What the names of the muscles and the sentence of the screen take for granted in the scenarios of the coherence: each tract
     * excites its muscle, the one that the original calls inhibitory too (issue #276).
     */
    @Test
    void theTractsOfTheCoherenceExciteTheirMuscles() {
        String id = "coherence-triceps-30-mvc-noise";
        LegacyConfig.Table synapses = config(id).tables().get("CONDUCTANCE_TYPE");
        List<String> c = synapses.columns();
        List<List<Object>> ofTheTracts = synapses.rows().stream().filter(row -> String.valueOf(row.get(c.indexOf("CD_CONDUCTANCE_TYPE")))
                .matches("TR (CM|RBE|RBI)_ext-MN .*") && ((Number) row.get(c.indexOf("ACTIVE"))).intValue() == 1).toList();
        assertThat(ofTheTracts).as("%s: three tracts, on three types of motoneuron", id).hasSize(9)
                .allSatisfy(row -> assertThat(((Number) row.get(c.indexOf("E"))).doubleValue()).as("%s, mV above the rest", row).isEqualTo(70));
    }

    @Test
    void everyNameIsInPortugueseInTheEditorAndInTheResults() {
        org.springframework.context.i18n.LocaleContext before = LocaleContextHolder.getLocaleContext();
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt"));
        try {
            for (String name : WholeCommand.everyName()) {
                assertThat(EditorTexts.t(name)).as(name).startsWith("Comando descendente do ").endsWith(name.substring(name.indexOf(" (")));
                assertThat(ResultLabels.translate(name)).as("%s in the results", name).isEqualTo(EditorTexts.t(name));
            }
        } finally {
            LocaleContextHolder.setLocaleContext(before);
        }
    }

    /** A calibrated scenario whose tract of the tibialis anterior has the 400 axons of the original, and so no name of its own here. */
    private static LegacyConfig triceps(String id) {
        return axons(config(id), "CM_flex", 400);
    }

    /** A scenario of the coherence, with the axons of version 3 of the profile in the three tracts. */
    private static LegacyConfig oneEach(String id) {
        return axons(axons(axons(triceps(id), "CM_ext", 1200), "RBE_ext", 1200), "RBI_ext", 1200);
    }

    /** The synapses of a tract given to another one. */
    private static LegacyConfig shared(LegacyConfig config, String from, String to) {
        LegacyConfig.Table synapses = config.tables().get("CONDUCTANCE_TYPE");
        int type = synapses.columns().indexOf("CD_CONDUCTANCE_TYPE");
        int active = synapses.columns().indexOf("ACTIVE");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : synapses.rows()) {
            String code = String.valueOf(row.get(type));
            boolean on = ((Number) row.get(active)).intValue() == 1;
            if (code.startsWith("TR " + to + "-MN ") && !on) {
                continue;   // the synapse of the other tract takes its place
            }
            List<Object> copy = new ArrayList<>(row);
            if (code.startsWith("TR " + from + "-MN ") && on) {
                copy.set(type, code.replace(from, to));
            }
            rows.add(copy);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("CONDUCTANCE_TYPE", new LegacyConfig.Table(synapses.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }

    /** The synapses of two tracts exchanged. */
    private static LegacyConfig exchanged(LegacyConfig config, String one, String other) {
        LegacyConfig.Table synapses = config.tables().get("CONDUCTANCE_TYPE");
        int type = synapses.columns().indexOf("CD_CONDUCTANCE_TYPE");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : synapses.rows()) {
            List<Object> copy = new ArrayList<>(row);
            String code = String.valueOf(row.get(type));
            copy.set(type, code.startsWith("TR " + one + "-") ? code.replace(one, other)
                    : code.startsWith("TR " + other + "-") ? code.replace(other, one) : code);
            rows.add(copy);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("CONDUCTANCE_TYPE", new LegacyConfig.Table(synapses.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }

    /** The name would leave out a muscle that the tract drives: the one of the original stays, with the note of issue #239. */
    @Test
    void aTractThatReachesAnotherMuscleKeepsTheNameOfTheOriginalWithTheNote() {
        LegacyConfig calibrated = axons(triceps("maximal-contraction-triceps"), "CM_ext", 1200);
        assertThat(WholeCommand.names(alsoTo(calibrated, "TA", 0))).as("a synapse that is off").isEqualTo(Map.of("CM_ext", TRICEPS));

        LegacyConfig both = alsoTo(calibrated, "TA", 1);
        assertThat(WholeCommand.names(both)).isEmpty();
        assertThat(WholeCommand.noted(both)).containsExactly("CM_ext");
        LegacyEditor editor = LegacyEditor.open(both, 1000, 0.05);
        TractCards cards = TractCards.of(editor.view("input", Map.of()), editor.tracts(), editor.tractCommands(), editor.wholeCommand());
        assertThat(cards.on()).filteredOn(TractCards.Card::whole).extracting(TractCards.Card::label)
                .containsExactly("Direct corticomotor (CM_ext)");
        assertThat(AllParameters.of(editor).toString()).contains("Direct corticomotor (CM_ext)").doesNotContain(TRICEPS)
                .contains("CM_ext: the axons stand for the whole descending command");

        ResultMenu.Element tracts = new ResultMenu.Element("dts", "Descending Tracts", List.of(),
                Map.of("DT", List.of(new ResultMenu.Option("CM_ext", "CM_ext"))), Map.of());
        ResultMenu.Menu menu = new ResultMenu.Menu(List.of(), List.of(), Map.of(), Map.of(), List.of(tracts), List.of(), List.of(), true, null)
                .withWholeCommand(WholeCommand.names(both), WholeCommand.noted(both));
        assertThat(menu.neural().get(0).neurons().get("DT")).containsExactly(new ResultMenu.Option("CM_ext", "CM_ext (whole descending command)"));
    }

    /** The pools whose motoneurons have an active synapse of a tract. */
    private static Set<String> poolsOf(LegacyConfig config, String tract) {
        LegacyConfig.Table synapses = config.tables().get("CONDUCTANCE_TYPE");
        List<String> c = synapses.columns();
        Set<String> pools = new TreeSet<>();
        for (List<Object> row : synapses.rows()) {
            if (String.valueOf(row.get(c.indexOf("CD_CONDUCTANCE_TYPE"))).startsWith("TR " + tract + "-MN ")
                    && ((Number) row.get(c.indexOf("ACTIVE"))).intValue() == 1) {
                pools.add(String.valueOf(row.get(c.indexOf("CD_NUCLEUS"))));
            }
        }
        return pools;
    }

    /** The synapses of a tract on some pools turned off. */
    private static LegacyConfig off(LegacyConfig config, String tract, Set<String> pools) {
        LegacyConfig.Table synapses = config.tables().get("CONDUCTANCE_TYPE");
        List<String> c = synapses.columns();
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : synapses.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if (String.valueOf(row.get(c.indexOf("CD_CONDUCTANCE_TYPE"))).startsWith("TR " + tract + "-MN ")
                    && pools.contains(String.valueOf(row.get(c.indexOf("CD_NUCLEUS"))))) {
                copy.set(c.indexOf("ACTIVE"), 0);
            }
            rows.add(copy);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("CONDUCTANCE_TYPE", new LegacyConfig.Table(c, rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }

    /** A synapse of CM_ext on another pool too, on or off, as those that it has on the soleus. */
    private static LegacyConfig alsoTo(LegacyConfig config, String pool, int active) {
        LegacyConfig.Table synapses = config.tables().get("CONDUCTANCE_TYPE");
        List<List<Object>> rows = new ArrayList<>(synapses.rows());
        for (List<Object> row : synapses.rows()) {
            if (String.valueOf(row.get(synapses.columns().indexOf("CD_CONDUCTANCE_TYPE"))).startsWith("TR CM_ext-MN ")
                    && "SOL".equals(row.get(synapses.columns().indexOf("CD_NUCLEUS")))) {
                List<Object> copy = new ArrayList<>(row);
                copy.set(synapses.columns().indexOf("CD_NUCLEUS"), pool);
                copy.set(synapses.columns().indexOf("ACTIVE"), active);
                rows.add(copy);
            }
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("CONDUCTANCE_TYPE", new LegacyConfig.Table(synapses.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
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
