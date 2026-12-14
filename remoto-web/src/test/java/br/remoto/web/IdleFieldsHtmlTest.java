package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The fields without effect as they reach the browser: what {@code IdleFieldsTest} checks against
 * the engine, this checks on the page, in both languages. The scenario is the default soleus
 * contraction, with the SOCDS muscle on the isometric ankle and the threshold by current.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class IdleFieldsHtmlTest {

    @org.junit.jupiter.api.io.TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir",
                () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void theHillParametersAreDimmedUnderTheSocdsMuscleAndTheNoteSaysWhy() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String html = screen(session, scenario(session), "musculotendon", "en-US");

        String twitch = section(html, "Twitch parameters (second-order critically-damped system)");
        assertThat(twitch).as("the twitch of the SOCDS muscle counts under the SOCDS muscle: no field of its"
                + " block is dimmed and the block has no note").doesNotContain("sem-efeito");

        String hill = section(html, "Mechanical parameters (Hill-type model)");
        assertThat(hill).as("the block of the Hill muscle says once, under its title, which choice leaves it"
                        + " without effect and which one makes it count")
                .contains("These fields: no effect with “Second-order critically-damped system”"
                        + " (Muscle model); in effect with “Hill-type Model”.");
        Matcher field = Pattern.compile("<input[^>]*name=\"p2\\.i0\\.optimalLength\"[^>]*>").matcher(hill);
        assertThat(field.find()).as("the optimal length is still a field of the form, to be edited and saved")
                .isTrue();
        assertThat(field.group()).as("dimmed, and saying why to a screen reader")
                .contains("sem-efeito").contains("aria-label=\"Value — Optimal Length [m] (no effect with")
                .doesNotContain("disabled").doesNotContain("readonly");
    }

    @Test
    void theNoteIsInPortugueseOnThePortuguesePage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String html = screen(session, scenario(session), "musculotendon", "pt-BR");

        assertThat(html).as("the note of the Hill block, with the names the Portuguese screens give the models")
                .contains("Estes campos: sem efeito com “Sistema de segunda ordem criticamente amortecido”"
                        + " (Modelo de músculo); com efeito com “Modelo do tipo Hill”.");
    }

    @Test
    void onlyTheFieldsOfTheChargeThresholdAreDimmedOnTheNerveScreen() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String html = screen(session, scenario(session), "stimulation", "en-US");

        String pulse = section(html, "Pulse and axon threshold (new in ReMoto 4)");
        assertThat(pulse).as("part of the block is dimmed, so the note says which fields it is about")
                .contains("Dimmed fields marked 1: no effect with “By current (original)” (Axon threshold);"
                        + " in effect with “By charge, with leak” or “Node of Ranvier”.")
                .contains("Dimmed fields marked 2: no effect with “By current (original)” (Axon threshold);"
                        + " in effect with “By charge, with leak”.");
        assertThat(tag(pulse, "select", "p2.i0.thresholdModel"))
                .as("the choice the marks depend on is not dimmed, and the page knows the marks follow it")
                .doesNotContain("sem-efeito").contains("data-decide=\"sim\"");
        assertThat(tag(pulse, "input", "p2.i0.tauMotor")).as("the time constant of the motor axons").contains("sem-efeito");
    }

    /**
     * What the page needs to dim the fields again when a combo changes, before the save (editor.js):
     * each field with a condition carries it, with the name of the choice on the row when each nerve
     * makes its own, and the form carries the messages of the notes with their slots open.
     */
    @Test
    void theFieldsCarryTheirConditionsForThePageToDimThemAgainWhenTheComboChanges() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String html = screen(session, scenario(session), "stimulation", "en-US");

        String width = tag(html, "input", "p2.i0.pulseWidth").replace("&quot;", "\"");
        assertThat(width).as("the condition of the pulse width: the threshold model of its own nerve, the values"
                        + " that make it count and their names, the saved one, and the label for the screen reader")
                .contains("data-precisa=\"[{\"a\":[{\"k\":\"thresholdModel\",\"row\":\"p2.i0.\"")
                .contains("\"v\":[\"charge\",\"node\"]").contains("\"w\":[\"By charge, with leak\",\"Node of Ranvier\"]")
                .contains("\"s\":\"current\"").contains("data-rotulo=\"");
        assertThat(tag(html, "select", "p2.i0.thresholdModel")).as("the choice itself counts under any choice")
                .doesNotContain("data-precisa");
        Matcher form = Pattern.compile("<form[^>]*id=\"form-tela\"[^>]*>").matcher(html);
        assertThat(form.find()).isTrue();
        assertThat(form.group().replace("&quot;", "\""))
                .as("the messages of the notes, in the language of the page, with {0} and {1} still open")
                .contains("data-idle-msgs=\"{\"idle\":\"no effect with {0}; in effect with {1}\"")
                .contains("\"marked\":\"Dimmed fields marked {0}: {1}.\"");
    }

    private static String tag(String html, String element, String name) {
        Matcher m = Pattern.compile("<" + element + "[^>]*name=\"" + Pattern.quote(name) + "\"[^>]*>").matcher(html);
        assertThat(m.find()).as("the field " + name).isTrue();
        return m.group();
    }

    /** The section of the screen with this title, up to the next section. */
    private static String section(String html, String title) {
        int start = html.indexOf(">" + title + "</h3>");
        assertThat(start).as("the section \"" + title + "\"").isPositive();
        int end = html.indexOf("<section", start);
        return html.substring(start, end < 0 ? html.length() : end);
    }

    private String screen(MockHttpSession session, String id, String screen, String language) throws Exception {
        return mvc.perform(get("/editor/" + id).param("screen", screen).session(session)
                        .header("Accept-Language", language))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private String scenario(MockHttpSession session) throws Exception {
        Scenario base = new JsonCodec()
                .read(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"), Scenario.class);
        String body = new String(new JsonCodec().toBytes(base), StandardCharsets.UTF_8);
        String response = mvc.perform(post("/api/scenarios").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(response, "$.id");
    }
}
