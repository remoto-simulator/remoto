package br.remoto.storage.scenario;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The table of the public scenarios that left (issue #195): what the API, the command line and pyremoto
 * say of each comes from it, so an entry that sends to a scenario that is not there would send nobody
 * anywhere.
 */
class FormerScenariosTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @TempDir
    Path tmp;

    @Test
    void eachOneLeftAndSendsToAPublicScenario() {
        assertThat(FormerScenarios.all()).as("the clones that issue #195 withdrew").hasSize(35);
        assertThat(FormerScenarios.all()).allSatisfy((id, former) -> {
            assertThat(former.id()).isEqualTo(id);
            assertThat(SCENARIOS.resolve(id + ".json")).as("%s left, and is not a public scenario", id).doesNotExist();
            assertThat(SCENARIOS.resolve("calibrated").resolve(id + ".diff.json")).as("the changes of %s", id).doesNotExist();
            assertThat(SCENARIOS.resolve(former.use() + ".json")).as("what to use instead of %s", id).exists();
            assertThat(former.code()).as("the code of %s", id).matches("[A-H][1-9][0-9]*");
            assertThat(former.reason()).as("the only reason the messages know").isEqualTo("withdrawn");
            assertThat(former.lastRelease()).as("the last release that has %s", id).isEqualTo("4.9.0");
        });
        assertThat(FormerScenarios.codes()).as("no two had the same code").hasSize(35);
    }

    @Test
    void theTwoClonesThatAnIssueUsesStay() {
        assertThat(FormerScenarios.find("ankle-position-perturbations-calibrated")).as("E18, issue #188").isEmpty();
        assertThat(FormerScenarios.find("ankle-clonus-calibrated")).as("E19, issue #188").isEmpty();
        assertThat(FormerScenarios.codes()).doesNotContain("E18", "E19", "A41", "A42");
    }

    /** A copy kept from an earlier release is a file like any other: it runs. */
    @Test
    void aFileIsFormerOnlyWhenItIsNotThere() throws Exception {
        Path file = tmp.resolve("remoto-16-recruitment-calibrated.json");

        assertThat(FormerScenarios.missing(file)).get().extracting(FormerScenarios.Former::use).isEqualTo("remoto-16-recruitment");
        assertThat(FormerScenarios.missing(Path.of("remoto-16-recruitment-calibrated"))).as("the id alone").isPresent();
        assertThat(FormerScenarios.missing(tmp.resolve("other.json"))).as("a file never known").isEmpty();
        assertThat(FormerScenarios.missing(tmp.getRoot())).as("a path with no name").isEmpty();
        Files.writeString(file, "{}");
        assertThat(FormerScenarios.missing(file)).as("a copy kept by someone").isEmpty();
        assertThat(FormerScenarios.find(null)).isEmpty();
    }
}
