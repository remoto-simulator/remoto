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

    /** Public scenario C9: CM_ext fires 400 imported trains. */
    private static final String WITH_TRAINS = "legacy-imported-spike-trains";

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
                "0: only the modulation counts", "Peak [spikes/s]", "Tracts that are off (5)", "(CM_flex)</h3>", "Synaptic noise", ">Save</button>",
                "id=\"trens\"", "id=\"notas-tela\"");
        String pt = screen(session, id, "pt-BR");
        assertThat(pt).containsSubsequence("até 140 disparos/s em cada axônio", "Ordem do processo gama", "Pico [disparos/s]", "Tratos desligados (5)");
        assertThat(en + pt).as("a message without its text").doesNotContain("??editor.");
        assertThat(count(en, "<section[^>]*cartao-trato")).isEqualTo(6);
    }

    /** The notes come last only in Descending Commands (issue #275): in the other screens they stay above Save. */
    @Test
    void theNotesComeAfterTheImportHereAndBeforeSaveElsewhere() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session);
        String html = screen(session, id, "en-US");
        assertThat(count(html, "id=\"notas-tela\"")).isEqualTo(1);
        assertThat(html).as("the link at the top").contains("href=\"#notas-tela\"");
        assertThat(html.indexOf("id=\"notas-tela\"")).isGreaterThan(html.indexOf(">Import and save</button>"));
        String other = body(get("/editor/" + id).param("screen", "stimulation").session(session).header("Accept-Language", "en-US"));
        assertThat(other).containsSubsequence("id=\"notas-tela\"", ">Save</button>");
    }

    /** Where the spikes of each tract come from, and the fields that no longer drive them (issue #275). */
    @Test
    void eachCardSaysWhereItsSpikesComeFrom() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String made = screen(session, copy(session), "en-US");
        assertThat(count(made, ">Spikes made by ReMoto<")).isEqualTo(6);
        assertThat(made).doesNotContain("Spikes imported from a file", "id=\"tirar-trens\"", "sem-efeito")
                .contains("The imported trains replace the spikes that ReMoto makes in the tract chosen");

        MockHttpSession other = new MockHttpSession();
        String id = copy(other, WITH_TRAINS);
        String en = screen(other, id, "en-US");
        assertThat(count(en, ">Spikes made by ReMoto<")).isEqualTo(5);
        assertThat(count(en, ">Spikes imported from a file<")).isEqualTo(1);
        assertThat(en).containsSubsequence("id=\"trato-0\"", "Spikes imported from a file",
                "This tract fires the 400 imported trains, one per axon, and the values below no longer drive its spikes.",
                "Take the imported trains out", "leave the scenario", "trains.csv?tract=DT:CM_ext", "Take out and save");
        assertThat(field(en, "mean")).contains("sem-efeito", "(does not drive the spikes: the tract fires its imported trains)")
                .doesNotContain("hidden=");
        assertThat(field(en, "quantity")).doesNotContain("sem-efeito");
        String pt = screen(other, id, "pt-BR");
        assertThat(pt).containsSubsequence("Disparos importados de um arquivo", "Este trato dispara os 400 trens importados",
                "Retirar os trens importados", "Retirar e salvar", "Os trens importados substituem os disparos que o ReMoto gera");
        assertThat(en + pt).as("a message without its text").doesNotContain("??editor.");
    }

    /** A save keeps the trains and the values of the dimmed fields, and one of these can still be changed. */
    @Test
    void savingATractWithImportedTrainsKeepsTheTrainsAndTheValues() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, WITH_TRAINS);
        String trains = trains(session, id);
        Map<String, String> form = form(screen(session, id, "en-US"));
        assertThat(form).containsEntry("p3.i0.trains", "kept").containsEntry("p0.i0.quantity", "400");
        save(session, id, form);
        assertThat(form(screen(session, id, "en-US"))).as("a save with nothing typed").isEqualTo(form);
        assertThat(trains(session, id)).isEqualTo(trains);

        form.put("p0.i0.std", "3");
        save(session, id, form);
        assertThat(field(screen(session, id, "en-US"), "std")).contains("sem-efeito").contains("value=\"3");
        assertThat(trains(session, id)).isEqualTo(trains);
    }

    /** The button of the card: the trains leave, and the tract is back to its generator, with its values. */
    @Test
    void theTrainsLeaveByTheButtonOfTheCard() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, WITH_TRAINS);
        Map<String, String> form = form(screen(session, id, "en-US"));

        // a page that is no longer the scenario: nothing leaves, and the card says why
        var refused = mvc.perform(remove(session, id).param("etag", "0")).andExpect(status().is3xxRedirection()).andReturn();
        assertThat(refused.getFlashMap().get("removeErrors")).asString().contains("were not taken out");
        assertThat(trains(session, id)).startsWith("axon,time_ms");

        var removed = mvc.perform(remove(session, id)).andExpect(status().is3xxRedirection()).andReturn();
        assertThat(removed.getResponse().getRedirectedUrl()).contains("screen=input").endsWith("#trato-0");
        String html = body(get("/editor/" + id).param("screen", "input").session(session).header("Accept-Language", "en-US")
                .flashAttrs(new LinkedHashMap<>(removed.getFlashMap())));
        assertThat(html).contains("The 400 imported trains were taken out, and the scenario was saved.")
                .doesNotContain("Spikes imported from a file", "id=\"tirar-trens\"");
        form.remove("p3.i0.trains");
        assertThat(form(html)).isEqualTo(form);
        mvc.perform(get("/editor/" + id + "/trains.csv").param("tract", "DT:CM_ext").session(session)).andExpect(status().isNotFound());
        // asked again, from a page left open: there is nothing to take out
        assertThat(mvc.perform(remove(session, id)).andReturn().getFlashMap().get("removeErrors")).isNotNull();

        mvc.perform(remove(new MockHttpSession(), id)).andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder remove(MockHttpSession session, String id) {
        return post("/editor/" + id + "/trains/remove").session(session).with(csrf()).param("tract", "DT:CM_ext")
                .header("Accept-Language", "en-US");
    }

    private String trains(MockHttpSession session, String id) throws Exception {
        return body(get("/editor/" + id + "/trains.csv").param("tract", "DT:CM_ext").session(session));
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
        return copy(session, "legacy-force-variability");
    }

    private String copy(MockHttpSession session, String scenario) throws Exception {
        mvc.perform(post("/api/scenarios/public/" + scenario + "/copy").session(session).with(csrf()));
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
