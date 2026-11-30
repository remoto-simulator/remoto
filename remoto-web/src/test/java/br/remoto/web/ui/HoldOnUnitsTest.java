package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Interface risk 10: Hold On overlays a graphic on another whatever their units.
 *
 * <p>The overlay runs in the browser and there is no JavaScript engine in this build, so this test
 * guards the source of results.js against the check being dropped. It is a net against removal,
 * not a proof that the browser refuses the overlay (not run in a browser).
 */
class HoldOnUnitsTest {

    private static final Path STATIC = Path.of("src", "main", "resources", "static", "js");

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    /**
     * Interface risk 10: Hold On drew a new graphic on the axes of the first one whatever its
     * units, so a potential in mV could sit on a force axis in N. A failure means the overlay is no
     * longer refused when the axes differ, or the refusal has no text in one of the languages.
     */
    @Test
    void holdOnRefusesAGraphicWithOtherUnits() throws IOException {
        String results = read(STATIC.resolve("results.js"));
        int check = results.indexOf("if (overlay && !sameAxes(slot.views[0], view))");
        int concat = results.indexOf("slot.views = overlay ? slot.views.concat([view]) : [view];");
        assertThat(check).as("the overlay checks the axes of the graphic already drawn").isPositive();
        assertThat(concat).as("before it adds the new graphic to them").isGreaterThan(check);
        assertThat(results).as("the axes are the same only if both labels (with their units) are")
                .contains("return a.xLabel === b.xLabel && a.yLabel === b.yLabel;");
        for (String file : new String[] {"messages.properties", "messages_pt.properties"}) {
            assertThat(read(Path.of("src", "main", "resources", file)))
                    .as("%s says why the overlay was refused", file).contains("js.holdOn.otherUnits=");
        }
    }
}
