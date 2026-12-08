package br.remoto.storage;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * config.json, and so the scenarioSha256 of a run, had CRLF line ends on Windows and LF on Linux for
 * the same scenario (issue #73, G27). The lines now end in LF on every system, and nothing else of
 * the format changed: on Linux and macOS the bytes, and the hashes, are the ones of before.
 */
class JsonCodecTest {

    @Test
    void theLinesEndInLfOnEverySystemAndNothingElseChanges() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", "x");
        value.put("legacy", Map.of("table", Map.of("columns", List.of("A", "B"), "rows", List.of(List.of(1, 2.5)))));
        String written = new String(new JsonCodec().toBytes(value), StandardCharsets.UTF_8);

        assertThat(written).doesNotContain("\r").contains("\n");
        String before = new String(JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build()
                .writeValueAsBytes(value), StandardCharsets.UTF_8);
        assertThat(written).isEqualTo(before.replace(System.lineSeparator(), "\n"));
    }
}
