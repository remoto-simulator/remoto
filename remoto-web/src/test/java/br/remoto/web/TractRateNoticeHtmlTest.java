package br.remoto.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The notice of a descending tract above the rate that an axon sustains, and what the axons stand for, as they reach the
 * browser in both languages (issue #230). When the notice shows is {@code TractRateNoticeTest}'s.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class TractRateNoticeHtmlTest {

    @org.junit.jupiter.api.io.TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void aTractAboveTheLimitIsNamedWithItsRateInTheLanguageOfThePage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, "maximal-contraction-triceps");
        String en = screen(session, id, "input", "en-US");
        assertThat(en).contains("id=\"aviso-taxa\"").contains("More than 100 spikes/s in each axon, in this scenario as saved.")
                .contains("(CM_ext), up to 300.").contains("fire at about 100 spikes/s")
                .contains("cortex, brain stem and interneurons").contains("not an anatomical count");
        String pt = screen(session, id, "input", "pt-BR");
        assertThat(pt).contains("Mais de 100 disparos/s em cada axônio, neste cenário como está salvo.")
                .contains("(CM_ext), até 300.").contains("disparam a cerca de 100 disparos/s")
                .contains("córtex, tronco encefálico e interneurônios").contains("não uma contagem anatômica");
        assertThat(en + pt).as("a message without its text").doesNotContain("??editor.tractRate");
        assertThat(screen(session, id, "motoneuron", "en-US")).as("only where the tracts are").doesNotContain("aviso-taxa");
    }

    /**
     * Beside "Saved." and before the menu of the screens, which in a narrow window is above the content: below the table
     * the notice was out of sight after a save, and in a phone "Saved." was too (issue #244).
     */
    @Test
    void afterASaveTheNoticeComesWithSavedBeforeTheMenuAndTheTables() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, "maximal-contraction-triceps");
        for (String language : List.of("en-US", "pt-BR")) {
            String html = body(get("/editor/" + id).param("screen", "input").param("saved", "1").session(session)
                    .header("Accept-Language", language));
            assertThat(html).containsSubsequence("class=\"recados-editor\"", language.equals("en-US") ? "Saved." : "Salvo.",
                    "id=\"aviso-taxa\"", "class=\"menu-editor", "<main", "id=\"form-tela\"");
            assertThat(html).as("only once").containsOnlyOnce("id=\"aviso-taxa\"");
        }
    }

    @Test
    void aScreenWithNothingToSayHasNoMessages() throws Exception {
        MockHttpSession session = new MockHttpSession();
        assertThat(screen(session, copy(session, "h-reflex-m-wave"), "input", "en-US")).doesNotContain("recados-editor");
    }

    @Test
    void aScenarioBelowTheLimitHasNoNotice() throws Exception {
        MockHttpSession session = new MockHttpSession();
        assertThat(screen(session, copy(session, "h-reflex-m-wave"), "input", "en-US")).doesNotContain("aviso-taxa");
    }

    private String copy(MockHttpSession session, String scenario) throws Exception {
        mvc.perform(post("/api/scenarios/public/" + scenario + "/copy").session(session).with(csrf()));
        List<String> ids = JsonPath.read(body(get("/api/scenarios").session(session)), "$[*].id");
        assertThat(ids).hasSize(1);
        return ids.get(0);
    }

    private String screen(MockHttpSession session, String id, String screen, String language) throws Exception {
        return body(get("/editor/" + id).param("screen", screen).session(session).header("Accept-Language", language));
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
