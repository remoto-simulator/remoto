package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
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

/**
 * The rule of the persistent calcium current on the site (issue #222): what a new scenario starts with, what one stored without
 * the rule keeps, and the notice as it reaches the browser, in both languages. When it shows is {@code CalciumNoticeTest}'s.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class CalciumNoticeHtmlTest {

    private static final String PUBLIC = "legacy-soleus-contraction";

    @org.junit.jupiter.api.io.TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    /** By the three ways of the site: Copy, Edit a copy, and the API, which pyremoto uses. */
    @Test
    void aNewScenarioHasTheRuleOfTheArticleAndTheFileSaysSo() throws Exception {
        for (MockHttpServletRequestBuilder create : List.of(
                post("/ui/scenarios/copy").param("publicScenarioId", PUBLIC),
                post("/ui/scenarios/edit-copy").param("publicScenarioId", PUBLIC),
                post("/api/scenarios/public/" + PUBLIC + "/copy"))) {
            MockHttpSession session = new MockHttpSession();
            mvc.perform(create.session(session).with(csrf()));
            List<String> ids = JsonPath.read(body(get("/api/scenarios").session(session)), "$[*].id");
            assertThat(ids).hasSize(1);
            assertThat(settings(session, ids.get(0))).containsEntry("persistentCalcium", "sustained");
            assertThat(body(get("/api/scenarios/" + ids.get(0) + "/export").session(session))).as("the file downloaded")
                    .containsPattern("\"persistentCalcium\"\\s*:\\s*\"sustained\"");
            assertThat(notice(screen(session, ids.get(0), "en-US"))).as("the notice is in the page, for the script to show").contains("hidden");
        }
        assertThat(body(get("/api/scenarios/public/" + PUBLIC))).as("the public one says so too (issue #226)")
                .containsPattern("\"persistentCalcium\"\\s*:\\s*\"sustained\"");
    }

    @Test
    void aStoredScenarioWithoutTheRuleOpensWithTheNoticeInTheLanguageOfThePage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = storedWithoutTheRule(session);

        String en = screen(session, id, "en-US");
        assertThat(notice(en)).doesNotContain("hidden");
        assertThat(en).contains("The result depends on the integration step.")
                .contains("“A little below the spike, sustained (Elias et al., 2012)” follows the article of the current")
                .contains("has to start from 0.").contains("See the notice above");
        String pt = screen(session, id, "pt-BR");
        assertThat(notice(pt)).doesNotContain("hidden");
        assertThat(pt).contains("O resultado depende do passo de integração.")
                .contains("“Pouco abaixo do disparo, mantida (Elias et al., 2012)” segue o artigo da corrente")
                .contains("precisa começar do 0.").contains("Ver o aviso acima");
        assertThat(en + pt).as("a message without its text").doesNotContain("??editor.calcium");
    }

    /** The notice stays by the choice, out of sight in a phone; the line that leads to it is at the top, and shows with it (issue #244). */
    @Test
    void aLineBeforeTheMenuLeadsToTheNotice() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String html = screen(session, storedWithoutTheRule(session), "en-US");
        assertThat(html).containsSubsequence("id=\"recado-calcio\"", "href=\"#aviso-calcio\"", "class=\"menu-editor", "id=\"aviso-calcio\"");
        assertThat(tag(html, "p", "id=\"recado-calcio\"")).doesNotContain("hidden");

        MockHttpSession other = new MockHttpSession();
        mvc.perform(post("/api/scenarios/public/" + PUBLIC + "/copy").session(other).with(csrf()));
        List<String> ids = JsonPath.read(body(get("/api/scenarios").session(other)), "$[*].id");
        assertThat(tag(screen(other, ids.get(0), "en-US"), "p", "id=\"recado-calcio\"")).as("with the rule of the article").contains("hidden");
    }

    /** What the script needs to follow the fields: their names, which exist in the form, and the values the notice is about. */
    @Test
    void theNoticeNamesTheThreeFieldsOfTheForm() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String html = screen(session, storedWithoutTheRule(session), "en-US");
        String notice = notice(html);
        assertThat(notice).contains("data-modelo-aviso=\"mnModelPulse\"").contains("data-regra-aviso=\"original\"");
        for (String attribute : List.of("data-modelo", "data-regra", "data-nivel")) {
            Matcher name = Pattern.compile(attribute + "=\"([^\"]+)\"").matcher(notice);
            assertThat(name.find()).as(attribute).isTrue();
            assertThat(html).as(attribute).containsPattern("<(select|input)[^>]* name=\"" + Pattern.quote(name.group(1)) + "\"");
        }
        assertThat(tag(html, "input", "value=\"0.3\"")).as("the level of the scenario").contains(group(notice, "data-nivel"));
    }

    /** Saving with the notice on the screen stores what the form has, and only adds the name of the rule the scenario ran with. */
    @Test
    void savingWithTheNoticeStoresWhatWasChosenAndNothingElse() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = storedWithoutTheRule(session);
        String notice = notice(screen(session, id, "en-US"));
        Map<String, Object> before = settings(session, id);

        save(session, id, Map.of(group(notice, "data-regra"), "original", group(notice, "data-nivel"), "0.4"));
        Map<String, Object> after = new LinkedHashMap<>(settings(session, id));
        assertThat(after.remove("persistentCalcium")).isEqualTo("original");
        assertThat(after).as("the other settings").containsAllEntriesOf(before);
        String html = screen(session, id, "en-US");
        assertThat(notice(html)).as("still there after the save").doesNotContain("hidden");
        assertThat(html).contains("value=\"0.4\"");

        save(session, id, Map.of(group(notice, "data-regra"), "sustained"));
        assertThat(settings(session, id)).containsEntry("persistentCalcium", "sustained");
        assertThat(notice(screen(session, id, "en-US"))).as("gone with the other rule").contains("hidden");
    }

    private void save(MockHttpSession session, String id, Map<String, String> fields) throws Exception {
        MockHttpServletRequestBuilder save = post("/editor/" + id).session(session).with(csrf()).param("screen", "motoneuron");
        fields.forEach(save::param);
        mvc.perform(save).andExpect(status().is3xxRedirection());
    }

    /** A scenario of before the choice, with the current on: the public file with the level at 0.3 and without its rule. */
    private String storedWithoutTheRule(MockHttpSession session) throws Exception {
        Scenario published = new JsonCodec().read(Path.of("..", "scenarios", PUBLIC + ".json"), Scenario.class);
        Map<String, Object> legacy = new LinkedHashMap<>(published.legacy());
        legacy.remove("settings");   // the rule is the only one it has
        String json = new String(new JsonCodec().toBytes(new Scenario(published.id(), published.name(), published.description(),
                published.schemaVersion(), published.seed(), published.durationMs(), published.stepMs(), published.engine(), legacy)),
                StandardCharsets.UTF_8);
        String level = json.replaceFirst("(?<row>\\[\\s*\"gammaCa\"\\s*,\\s*17\\s*,\\s*\"[^\"]*\"\\s*,\\s*)0(\\.0)?", "${row}0.3");
        assertThat(level).isNotEqualTo(json).doesNotContain("persistentCalcium");
        return JsonPath.read(mvc.perform(post("/api/scenarios").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(level)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
    }

    private Map<String, Object> settings(MockHttpSession session, String id) throws Exception {
        Scenario s = new JsonCodec().fromBytes(body(get("/api/scenarios/" + id).session(session)).getBytes(StandardCharsets.UTF_8),
                Scenario.class);
        Map<String, Object> settings = new LinkedHashMap<>();
        if (s.legacy().get("settings") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> settings.put(String.valueOf(k), v));
        }
        return settings;
    }

    private String screen(MockHttpSession session, String id, String language) throws Exception {
        return body(get("/editor/" + id).param("screen", "motoneuron").session(session).header("Accept-Language", language));
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String notice(String html) {
        return tag(html, "div", "id=\"aviso-calcio\"");
    }

    private static String tag(String html, String element, String having) {
        Matcher m = Pattern.compile("<" + element + "[^>]*" + Pattern.quote(having) + "[^>]*>").matcher(html);
        assertThat(m.find()).as("a <%s> with %s", element, having).isTrue();
        return m.group();
    }

    private static String group(String tag, String attribute) {
        Matcher m = Pattern.compile(attribute + "=\"([^\"]+)\"").matcher(tag);
        assertThat(m.find()).as(attribute).isTrue();
        return m.group(1);
    }
}
