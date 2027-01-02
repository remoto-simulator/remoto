package br.remoto.storage.scenario;

import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static br.remoto.storage.StorageTestSupport.scenario;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The signature that lets the list of runs keep the public scenarios it read (issue #54): it must
 * change whenever what {@code list()} would give can have changed, and only then.
 */
class PublicScenarioCatalogTest {

    @TempDir
    Path data;

    @Test
    void theSignatureChangesWithTheFolderAndOnlyWithIt() throws Exception {
        Path folder = Files.createDirectories(data.resolve("public"));
        JsonCodec json = new JsonCodec();
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(data, folder), json);
        Path a = folder.resolve("a.json");
        json.writeAtomically(a, scenario("A"));

        long first = catalog.signature();
        assertThat(catalog.signature()).as("nothing changed").isEqualTo(first);

        json.writeAtomically(folder.resolve("b.json"), scenario("B"));
        long added = catalog.signature();
        assertThat(added).as("a file added").isNotEqualTo(first);

        json.writeAtomically(a, scenario("A, longer name"));
        Files.setLastModifiedTime(a, FileTime.fromMillis(Files.getLastModifiedTime(a).toMillis() + 2_000));
        long rewritten = catalog.signature();
        assertThat(rewritten).as("a file rewritten").isNotEqualTo(added);

        Files.delete(folder.resolve("b.json"));
        assertThat(catalog.signature()).as("a file removed").isNotEqualTo(rewritten);
    }

    /**
     * A scenario is calibrated when it has its list of changes in {@code calibrated/} (issue #169):
     * the map gives each clone and the scenario it is written from, and a list added or removed
     * changes the signature, so the list of runs reads the folder again.
     */
    @Test
    void theCalibratedClonesComeFromTheirListsOfChanges() throws Exception {
        Path folder = Files.createDirectories(data.resolve("public"));
        Path calibrated = Files.createDirectories(folder.resolve(PublicScenarioCatalog.CALIBRATED));
        JsonCodec json = new JsonCodec();
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(data, folder), json);
        json.writeAtomically(folder.resolve("a.json"), scenario("A"));
        json.writeAtomically(folder.resolve("a-calibrated.json"), scenario("A, calibrated"));
        long before = catalog.signature();

        Files.writeString(calibrated.resolve("a-calibrated.diff.json"),
                "{\"from\": \"a\", \"name\": \"A, calibrated\", \"tables\": []}");
        Files.writeString(calibrated.resolve("notes.json"), "{\"from\": \"a\"}");

        assertThat(catalog.calibratedFrom()).as("only the lists of changes, by the id of their clone")
                .containsExactly(java.util.Map.entry("a-calibrated", "a"));
        assertThat(catalog.notCompared()).as("no list says it was not compared").isEmpty();
        Files.writeString(calibrated.resolve("b-calibrated.diff.json"),
                "{\"from\": \"a\", \"name\": \"B\", \"profile\": \"ankle\", \"compared\": false}");
        assertThat(catalog.notCompared()).as("the clone not yet compared with people (issue #170)")
                .containsExactly("b-calibrated");
        assertThat(catalog.signature()).as("a list of changes added").isNotEqualTo(before);
        assertThat(catalog.list()).as("the lists are not scenarios").hasSize(2);
    }

    /** The origin is about the public scenario: it is read apart, and a scenario without one is not in the map. */
    @Test
    void theOriginOfAScenarioIsInItsFileAndNotInTheScenario() throws Exception {
        Path folder = Files.createDirectories(data.resolve("public"));
        JsonCodec json = new JsonCodec();
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(data, folder), json);
        json.writeAtomically(folder.resolve("a.json"), scenario("A"));
        String text = Files.readString(folder.resolve("a.json"));
        Files.writeString(folder.resolve("legacy-b.json"), text.replaceFirst("\\{",
                "{ \"origin\" : { \"name\" : \"old-b\", \"title\" : \"Old B\", \"source\" : \"ReMoto\", \"number\" : 17, "
                        + "\"model\" : { \"name\" : \"M\", \"version\" : 2, \"status\" : \"under test\" } },"));

        assertThat(catalog.origins()).containsExactly(java.util.Map.entry("legacy-b",
                new PublicScenarioCatalog.Origin("old-b", "Old B", "ReMoto", 17, null,
                        new PublicScenarioCatalog.Model("M", 2, "under test"))));
        assertThat(catalog.find("legacy-b").orElseThrow().withId("a")).isEqualTo(catalog.find("a").orElseThrow());
        assertThat(PublicScenarioCatalog.isLegacy("legacy-b")).isTrue();
        assertThat(PublicScenarioCatalog.isLegacy("a")).isFalse();
    }

    /** Each scenario of the short list exists, and is neither legacy nor calibrated (issue #194). */
    @Test
    void aScenarioKeptToCompareIsNeitherLegacyNorCalibrated() {
        assertThat(PublicScenarioCatalog.isCalibrated("a")).isTrue();
        assertThat(PublicScenarioCatalog.isCalibrated("legacy-b")).isFalse();
        assertThat(PublicScenarioCatalog.TO_COMPARE).isNotEmpty().allSatisfy(id -> {
            assertThat(Path.of("..", "scenarios", id + ".json")).as("the public scenario %s", id).exists();
            assertThat(PublicScenarioCatalog.isLegacy(id)).as("%s, legacy", id).isFalse();
            assertThat(PublicScenarioCatalog.isCalibrated(id)).as("%s, calibrated", id).isFalse();
        });
    }

    @Test
    void withoutTheFolderNoScenarioIsCalibrated() throws Exception {
        Path folder = Files.createDirectories(data.resolve("public"));
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(data, folder), new JsonCodec());

        assertThat(catalog.calibratedFrom()).isEmpty();
    }

    @Test
    void existsSaysWhetherTheFileIsThereWithoutReadingIt() throws Exception {
        Path folder = Files.createDirectories(data.resolve("public"));
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(data, folder), new JsonCodec());
        Files.writeString(folder.resolve("broken.json"), "not json");

        assertThat(catalog.exists("broken")).as("there, even if it would not read").isTrue();
        assertThat(catalog.exists("missing")).isFalse();
        assertThat(catalog.exists("../public/broken")).as("an unsafe id").isFalse();
    }

    /** The layers are read from their file, which is in the signature, and with no file nothing is in them (issue #189). */
    @Test
    void theLayersComeFromTheirFile() throws Exception {
        Path folder = Files.createDirectories(data.resolve("public"));
        Path file = Files.createDirectories(folder.resolve(PublicScenarioCatalog.CALIBRATED)).resolve(PublicScenarioCatalog.LAYERS);
        PublicScenarioCatalog catalog = new PublicScenarioCatalog(new DataLayout(data, folder), new JsonCodec());
        long before = catalog.signature();
        assertThat(catalog.layers()).isEqualTo(new PublicScenarioCatalog.Layers(null, null, null));

        Files.writeString(file, """
                {"main": ["b", "a"], "own": {"a": {"x": "why"}},
                 "variants": {"c": {"y": "twice", "x": "half"}}, "others": {"d": "far from people"}}""");

        assertThat(catalog.signature()).as("the file of the layers").isNotEqualTo(before);
        PublicScenarioCatalog.Layers layers = catalog.layers();
        assertThat(layers.main()).containsExactly("b", "a");
        assertThat(layers.variants().get("c").values()).as("in the order of the file").containsExactly("twice", "half");
        assertThat(layers.others()).containsExactly(java.util.Map.entry("d", "far from people"));
    }
}
