package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A triangle or a trapezoid whose window is longer than the shape is refused (finding 2.16): past
 * the shape its fall has no floor, and a joint angle of 5° with a 10 ms ramp over 300 ms went to
 * −135°.
 */
class LegacySignalShapesTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private Scenario stretch() throws IOException {
        return mapper.readValue(Files.readAllBytes(SCENARIOS.resolve("legacy-stretch-reflex.json")), Scenario.class);
    }

    /** The stretch scenario with its joint-angle signal changed: shape, tfin and width. */
    @SuppressWarnings("unchecked")
    private Scenario withAngleSignal(String shape, double tfin, double width) throws IOException {
        Scenario s = stretch();
        Map<String, Object> legacy = mapper.convertValue(s.legacy(), new TypeReference<Map<String, Object>>() { });
        Map<String, Object> signal = (Map<String, Object>) ((Map<String, Object>) legacy.get("settings"))
                .get("jointAngleSignal");
        signal.put("shape", shape);
        signal.put("tfin", tfin);
        signal.put("width", width);
        return new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), s.durationMs(),
                s.stepMs(), s.engine(), legacy);
    }

    @Test
    void thePublicStretchFitsItsTrapezoid() throws IOException {
        // 700 to 1000 ms with width 100: rise, plateau and fall, three widths exactly
        assertThat(LegacySignalShapes.problems(stretch())).isEmpty();
        assertThat(ScenarioValidator.validate(stretch())).isEmpty();
    }

    @Test
    void aShorterRampOverTheSameWindowIsRefused() throws IOException {
        // the change that took the ankle to −135°: width 10, window still 300 ms
        Scenario s = withAngleSignal("trapezoid", 1000, 10);

        assertThat(ScenarioValidator.validate(s)).singleElement().asString()
                .startsWith("legacy: settings.jointAngleSignal")
                .contains("700 to 1000 ms").contains("3 × width = 30 ms").contains("TFIN = 730");
    }

    @Test
    void theShorterRampWithItsOwnWindowFits() throws IOException {
        // the campaign's fast stretch: width 10 and tfin 730
        assertThat(LegacySignalShapes.problems(withAngleSignal("trapezoid", 730, 10))).isEmpty();
    }

    @Test
    void aTriangleTakesTwoWidths() throws IOException {
        assertThat(LegacySignalShapes.problems(withAngleSignal("triangle", 900, 100))).isEmpty();
        assertThat(LegacySignalShapes.problems(withAngleSignal("triangle", 1000, 100))).singleElement().asString()
                .contains("2 × width = 200 ms").contains("TFIN = 900");
    }

    @Test
    void aZeroWidthIsRefused() throws IOException {
        assertThat(LegacySignalShapes.problems(withAngleSignal("trapezoid", 700, 0))).singleElement().asString()
                .contains("a width greater than zero");
    }

    @Test
    void otherShapesAreNotChecked() throws IOException {
        assertThat(LegacySignalShapes.problems(withAngleSignal("constant", 5000, 1))).isEmpty();
    }

    @Test
    void everyPublicScenarioPasses() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                Scenario s = mapper.readValue(Files.readAllBytes(f), Scenario.class);
                assertThat(LegacySignalShapes.problems(s)).as(f.getFileName().toString()).isEmpty();
            }
        }
    }
}
