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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The cards of Descending Commands as they reach the browser, and what a save does with a field out of sight (issue #246). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class TractCardsHtmlTest {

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
    void eachTractHasACardAndThoseThatAreOffComeAfter() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session);
        String en = screen(session, id, "en-US");
        assertThat(en).containsSubsequence("(CM_ext)</h3>", "up to 140 spikes/s in each axon", "Order of the gamma process",
                "0: only the modulation counts", "Peak [spikes/s]", "Tracts that are off (5)", "(CM_flex)</h3>", "Synaptic noise", "id=\"trens\"");
        String pt = screen(session, id, "pt-BR");
        assertThat(pt).containsSubsequence("até 140 disparos/s em cada axônio", "Ordem do processo gama", "Pico [disparos/s]", "Tratos desligados (5)");
        assertThat(en + pt).as("a message without its text").doesNotContain("??editor.");
        assertThat(count(en, "<section[^>]*cartao-trato")).isEqualTo(6);
    }

    /** The width is out of sight with a constant command: the page still posts it, and the save keeps it. */
    @Test
    void aValueOutOfSightSurvivesASave() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session);
        Map<String, String> form = form(screen(session, id, "en-US"));
        assertThat(form).containsEntry("p0.i0.cdSignal", "constant").containsKeys("p0.i0.width", "p0.i0.modFactor", "p2.i0.rateSeries");
        form.put("p0.i0.width", "123.5");
        form.put("p0.i0.amp", "90");
        save(session, id, form);
        String html = screen(session, id, "en-US");
        assertThat(field(html, "width")).contains("hidden").contains("123.5");
        assertThat(field(html, "amp")).doesNotContain("hidden=").contains("90");

        Map<String, String> again = form(html);
        save(session, id, again);
        assertThat(form(screen(session, id, "en-US"))).as("a save with nothing typed").isEqualTo(again);
    }

    @Test
    void theRateFollowsTheFormAndNothingIsSaved() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session);
        Map<String, String> form = form(screen(session, id, "en-US"));
        // the mean ISI of 0 of this scenario stays 0: the handler raises it to 0.1 ms, and the file keeps whole ms
        assertThat(JsonPath.<String>read(commands(session, id, form), "$[0].rate")).isEqualTo("up to 140 spikes/s in each axon");
        form.put("p0.i0.mean", "1.5");
        String json = commands(session, id, form);
        assertThat(JsonPath.<String>read(json, "$[0].rate")).isEqualTo("up to 1,140 spikes/s in each axon");
        assertThat(JsonPath.<String>read(json, "$[0].interval")).isEqualTo("= 1,000 spikes/s");
        assertThat(JsonPath.<Boolean>read(json, "$[0].above")).isTrue();
        assertThat(form(screen(session, id, "en-US"))).containsEntry("p0.i0.mean", "0.0");

        form.put("p0.i0.mean", "abc");
        assertThat(commands(session, id, form)).as("a value the save refuses").isEqualTo("[]");
    }

    /** The first refused value has to be in sight, whatever the choices of its tract. */
    @Test
    void aRefusedValueIsInSight() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session);
        Map<String, String> form = form(screen(session, id, "en-US"));
        form.put("p0.i0.width", "abc");
        MockHttpServletRequestBuilder post = post("/editor/" + id).session(session).with(csrf()).param("screen", "input")
                .header("Accept-Language", "en-US");
        form.forEach(post::param);
        assertThat(field(body(post), "width")).contains("data-recusado").doesNotContain("hidden=");
    }

    private String commands(MockHttpSession session, String id, Map<String, String> form) throws Exception {
        MockHttpServletRequestBuilder post = post("/editor/" + id + "/tract-commands").session(session).with(csrf())
                .header("Accept-Language", "en-US");
        form.forEach(post::param);
        return body(post);
    }

    private void save(MockHttpSession session, String id, Map<String, String> form) throws Exception {
        MockHttpServletRequestBuilder post = post("/editor/" + id).session(session).with(csrf()).param("screen", "input");
        form.forEach(post::param);
        mvc.perform(post).andExpect(status().is3xxRedirection());
    }

    /** The first card's field, from its box to the next one. */
    private static String field(String html, String property) {
        Matcher m = Pattern.compile("<div[^>]*data-campo=\"" + property + "\".*?</div>", Pattern.DOTALL).matcher(html);
        assertThat(m.find()).as(property).isTrue();
        return m.group();
    }

    /** What a browser posts of the parameters of the page. */
    private static Map<String, String> form(String html) {
        Map<String, String> form = new LinkedHashMap<>();
        Matcher input = Pattern.compile("<input[^>]*name=\"(p\\d+\\.i\\d+\\.[^\"]+)\"[^>]*>").matcher(html);
        while (input.find()) {
            if (input.group().contains("checkbox") && !input.group().contains("checked=")) {
                continue;
            }
            Matcher value = Pattern.compile(" value=\"([^\"]*)\"").matcher(input.group());
            form.put(input.group(1), value.find() ? value.group(1) : "");
        }
        Matcher select = Pattern.compile("<select[^>]*name=\"(p\\d+\\.i\\d+\\.[^\"]+)\"[^>]*data-salvo=\"([^\"]*)\"").matcher(html);
        while (select.find()) {
            form.put(select.group(1), select.group(2));
        }
        return form;
    }

    private static int count(String text, String pattern) {
        return (int) Pattern.compile(pattern).matcher(text).results().count();
    }

    private String copy(MockHttpSession session) throws Exception {
        mvc.perform(post("/api/scenarios/public/legacy-force-variability/copy").session(session).with(csrf()));
        List<String> ids = JsonPath.read(body(get("/api/scenarios").session(session)), "$[*].id");
        assertThat(ids).hasSize(1);
        return ids.get(0);
    }

    private String screen(MockHttpSession session, String id, String language) throws Exception {
        return body(get("/editor/" + id).param("screen", "input").session(session).header("Accept-Language", language));
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
