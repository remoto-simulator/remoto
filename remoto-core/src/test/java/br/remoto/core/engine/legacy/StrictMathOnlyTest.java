package br.remoto.core.engine.legacy;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The transcendental functions of the core go through {@link StrictMath} (engine {@code strict1},
 * section 1 of MODEL-NOTES.md): {@link Math#pow}, {@link Math#exp} and their kin may give another
 * last bit on another machine, and one bit is enough for two runs of the same scenario to part.
 * The weight of the tracts by size (issue #159) came in with {@code Math.pow}, and five public
 * scenarios gave other results on macOS arm64 than on x86-64 until {@code tsw2}. A failure names
 * the file and the line; {@code Math.max}, {@code Math.abs}, {@code Math.sqrt} and the like are
 * exact on every machine and are not checked.
 *
 * <p>Since engine {@code exp1} (issue #253) the core has an exponential of its own,
 * {@link br.remoto.core.model.Exponential}, for the channels and the synapses. It is allowed because it has only plain
 * arithmetic, which since Java 17 gives the same bits everywhere, and because {@code ExponentialTest} holds those bits
 * on Linux, Windows and macOS arm64. Another function of this kind needs both things too.
 */
class StrictMathOnlyTest {

    private static final Path MAIN = Path.of("src", "main", "java");

    /** The functions of {@link Math} that the specification lets differ from {@link StrictMath}. */
    private static final Pattern LOOSE = Pattern.compile("(?<![\\w.])Math\\.(pow|exp|expm1|log|log10|log1p|sin|cos"
            + "|tan|asin|acos|atan|atan2|sinh|cosh|tanh|cbrt|hypot)\\s*\\(");

    @Test
    void theCoreHasNoTranscendentalFunctionOfMath() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String code = withoutComment(lines.get(i));
                    Matcher m = LOOSE.matcher(code);
                    if (m.find()) {
                        found.add(MAIN.relativize(file) + ":" + (i + 1) + ": " + code.strip());
                    }
                }
            }
        }
        assertThat(found).as("calls of Math that may give another bit on another machine; use StrictMath, or Exponential.exp").isEmpty();
    }

    /** The line without what follows //, and without a line of a block comment or of javadoc. */
    private static String withoutComment(String line) {
        String t = line.strip();
        if (t.startsWith("*") || t.startsWith("/*")) {
            return "";
        }
        int i = line.indexOf("//");
        return i < 0 ? line : line.substring(0, i);
    }
}
