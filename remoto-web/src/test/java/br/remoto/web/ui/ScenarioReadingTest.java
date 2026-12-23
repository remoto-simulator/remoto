package br.remoto.web.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * The text of a scenario is shown in parts, cut from its description (the tab "Cenários",
 * 23/12/2026): what it is, what to look at, what to change, and the details, closed.
 */
class ScenarioReadingTest {

    @Test
    void eachPartIsWhereThePageShowsIt() {
        ScenarioReading r = ScenarioReading.of("A pulse gives the M wave. It is small. Look at the EMG after the M. "
                + "Force of 350 N. That is 0.35 of the maximum. Change the intensity to 8 mA. From Watanabe (R. N. Watanabe, 2013).");
        assertThat(r.summary()).isEqualTo("A pulse gives the M wave. It is small.");
        assertThat(r.look()).as("a capital that ends a sentence is no initial").isEqualTo("Look at the EMG after the M.");
        assertThat(r.change()).isEqualTo("Change the intensity to 8 mA.");
        assertThat(r.details()).as("the initials of a person end no sentence").containsExactly(
                "Force of 350 N. That is 0.35 of the maximum. From Watanabe (R. N. Watanabe, 2013).");
    }

    @Test
    void aDescriptionOfOnesOwnMayHaveNoParts() {
        assertThat(ScenarioReading.of(null).summary()).isEmpty();
        assertThat(ScenarioReading.of(" ").details()).isEmpty();
        ScenarioReading r = ScenarioReading.of("Look at the force");
        assertThat(r.summary()).isEqualTo("Look at the force");
        assertThat(r.look()).isNull();
        assertThat(r.change()).isNull();
    }

    /** Every sentence of a description is in one part, and only once. A failure shows the scenario. */
    @Test
    void noSentenceOfAPublicScenarioIsLost() throws Exception {
        for (String file : List.of("scenario-texts_en.properties", "scenario-texts_pt.properties")) {
            Properties texts = new Properties();
            try (Reader in = Files.newBufferedReader(Path.of("src", "main", "resources", file), StandardCharsets.UTF_8)) {
                texts.load(in);
            }
            for (String key : texts.stringPropertyNames()) {
                if (!key.endsWith(".description")) {
                    continue;
                }
                ScenarioReading r = ScenarioReading.of(texts.getProperty(key));
                List<String> parts = new ArrayList<>(ScenarioReading.sentences(r.summary()));
                parts.addAll(ScenarioReading.sentences(r.look()));
                parts.addAll(ScenarioReading.sentences(r.change()));
                r.details().forEach(d -> parts.addAll(ScenarioReading.sentences(d)));
                assertThat(parts).as("%s in %s", key, file)
                        .containsExactlyInAnyOrderElementsOf(ScenarioReading.sentences(texts.getProperty(key)));
                assertThat(r.look()).as("%s in %s says what to look at", key, file).isNotNull();
            }
        }
    }
}
