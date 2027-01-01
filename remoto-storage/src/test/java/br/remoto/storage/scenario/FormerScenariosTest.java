package br.remoto.storage.scenario;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The table of the public scenarios that left (issue #195) or were renamed (issue #193): what the API, the command line and pyremoto
 * say of each comes from it, so an entry that sends to a scenario that is not there would send nobody
 * anywhere.
 */
class FormerScenariosTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @TempDir
    Path tmp;

    @Test
    void eachOneSendsToAPublicScenario() {
        assertThat(FormerScenarios.all().values().stream().filter(FormerScenarios.Former::renamed))
                .as("the scenarios that issues #193 (79) and #194 (1) renamed").hasSize(80);
        assertThat(FormerScenarios.all().values().stream().filter(f -> !f.renamed()))
                .as("the clones that issues #195 (35) and #194 (8, each with its name until 4.9.0 and that until 4.14.0) withdrew").hasSize(51);
        assertThat(FormerScenarios.all()).allSatisfy((id, former) -> {
            assertThat(former.id()).isEqualTo(id);
            assertThat(SCENARIOS.resolve(id + ".json")).as("no public scenario has the id %s", id).doesNotExist();
            assertThat(SCENARIOS.resolve("calibrated").resolve(id + ".diff.json")).as("the changes of %s", id).doesNotExist();
            assertThat(SCENARIOS.resolve(former.use() + ".json")).as("what to use instead of %s", id).exists();
            assertThat(former.code()).as("the code of %s", id).matches("[A-H][1-9][0-9]*");
            assertThat(former.reason()).as("a reason the messages know").isIn("withdrawn", "renamed");
            assertThat(former.lastRelease()).as("the last release that has %s", id).isIn("4.9.0", "4.14.0");
        });
        assertThat(FormerScenarios.codes()).as("no two scenarios had the same code").hasSize(43);
    }

    /**
     * Every public scenario has its origin in its file (issue #193), and the name it had there is that of
     * the table: a scenario without one, or a former name missing from the table, fails here. The number is
     * that of the configuration in the original database, and a calibrated one names its original.
     */
    @Test
    void everyPublicScenarioHasItsOriginAndItsFormerNameIsInTheTable() throws Exception {
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new br.remoto.storage.DataLayout(tmp, SCENARIOS),
                new br.remoto.storage.JsonCodec());
        java.util.Map<String, PublicScenarioCatalog.Origin> origins = catalog.origins();
        java.util.Set<String> renamed = new java.util.TreeSet<>();
        for (br.remoto.core.scenario.Scenario s : catalog.list()) {
            PublicScenarioCatalog.Origin origin = origins.get(s.id());
            assertThat(origin).as("the field origin of scenarios/%s.json", s.id()).isNotNull();
            assertThat(origin.source()).as("the source of %s", s.id()).isNotBlank();
            assertThat(origin.from()).as("the original of %s", s.id()).isEqualTo(catalog.calibratedFrom().get(s.id()));
            if (origin.name() != null) { // null for a scenario newer than 4.9.0
                assertThat(FormerScenarios.current(origin.name())).as("what the former name of %s leads to", s.id()).isEqualTo(s.id());
                if (!origin.name().equals(s.id())) {
                    renamed.add(origin.name());
                }
            }
            if (origin.number() != null) {
                assertThat(s.legacy().get("idConfiguration")).as("the number of %s", s.id()).isEqualTo(origin.number());
            }
            assertThat(s.id()).as("no origin, no old number and no -calibrated in the name")
                    .doesNotContainPattern("projectfr|remoto|aidp|ia880|demo|calibrated");
        }
        assertThat(renamed).as("the former names in the files and those in the table").isEqualTo(FormerScenarios.all()
                .values().stream().filter(f -> f.renamed() && f.lastRelease().equals("4.9.0")).map(FormerScenarios.Former::id)
                .collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new)));
    }

    /** A run kept under a former name leads to the scenario; the id of one that left leads nowhere. */
    @Test
    void aFormerNameLeadsToTheScenarioAsItIsNow() {
        assertThat(FormerScenarios.current("aidp-force-task-s1")).isEqualTo("legacy-force-task-demyelinated");
        assertThat(FormerScenarios.current("legacy-force-task-demyelinated")).isEqualTo("legacy-force-task-demyelinated");
        assertThat(FormerScenarios.current("aidp-force-task-s1-calibrated")).as("withdrawn")
                .isEqualTo("aidp-force-task-s1-calibrated");
        assertThat(FormerScenarios.current(null)).isNull();
    }

    /** The names of releases 4.10.0 to 4.14.0 that are not in use (issue #194): a link or a script with one is told what to use. */
    @Test
    void theNamesThatOnlyTheReleasesUntil414HadAreInTheTable() {
        assertThat(FormerScenarios.current("force-variability-5-mvc-ageing")).isEqualTo("force-variability-triceps-5-mvc-ageing");
        assertThat(FormerScenarios.all().values().stream().filter(f -> f.lastRelease().equals("4.14.0") && !f.renamed())
                .map(FormerScenarios.Former::id)).containsExactlyInAnyOrder("force-variability-10-mvc", "force-variability-30-mvc",
                "maximal-contraction-triceps-high-tension", "constant-command-triceps-5-mvc-continuous",
                "constant-command-triceps-10-mvc-continuous", "constant-command-triceps-20-mvc-continuous",
                "coherence-triceps-30-mvc", "clonus");
    }

    @Test
    void theClonesThatStayKeepTheirCodesAndThoseThatLeftKeepTheirsFromTheOthers() {
        assertThat(FormerScenarios.find("ankle-perturbations")).as("E18, issue #188").isEmpty();
        assertThat(FormerScenarios.codes()).doesNotContain("E18", "A41", "A42")
                .as("the eight that issue #194 withdrew").contains("A14", "A15", "A21", "A25", "A26", "A27", "A28", "E19");
    }

    /** A copy kept from an earlier release is a file like any other: it runs. */
    @Test
    void aFileIsFormerOnlyWhenItIsNotThere() throws Exception {
        Path file = tmp.resolve("remoto-16-recruitment-calibrated.json");

        assertThat(FormerScenarios.missing(file)).get().extracting(FormerScenarios.Former::use).isEqualTo("legacy-recruitment-ramp");
        assertThat(FormerScenarios.missing(Path.of("remoto-16-recruitment-calibrated"))).as("the id alone").isPresent();
        assertThat(FormerScenarios.missing(tmp.resolve("other.json"))).as("a file never known").isEmpty();
        assertThat(FormerScenarios.missing(tmp.getRoot())).as("a path with no name").isEmpty();
        Files.writeString(file, "{}");
        assertThat(FormerScenarios.missing(file)).as("a copy kept by someone").isEmpty();
        assertThat(FormerScenarios.find(null)).isEmpty();
    }
}
