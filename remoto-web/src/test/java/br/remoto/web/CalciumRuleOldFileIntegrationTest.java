package br.remoto.web;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.run.RunRepository;
import br.remoto.web.security.CallerResolver;
import br.remoto.web.sim.SimulationService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A scenario of before the rule of the persistent calcium current (issue #222), with the pulse membrane and the current on:
 * by whatever way it enters the site, it goes on running with the rule "original", with the same results, bit for bit. The
 * command line is {@code RemotoCliTest}'s, and the engine {@code NewScenarioTest}'s.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class CalciumRuleOldFileIntegrationTest {

    private static final String RULE = "persistentCalcium";

    /** The engine of 4.11.0, the last release where the editor did not write the rule. */
    private static final String FORMER_ENGINE = "remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1"
            + "-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1";

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    SimulationService simulations;

    @Autowired
    RunRepository repository;

    private final JsonCodec codec = new JsonCodec();
    private final MockHttpSession session = new MockHttpSession();
    private final List<String> runs = new ArrayList<>();
    private String old;

    @BeforeEach
    void aScenarioOfBeforeTheRule() throws Exception {
        // the public file has the rule since issue #226, and is its only setting
        String json = text(withSettings(codec.read(Path.of("..", "scenarios", "legacy-soleus-contraction.json"), Scenario.class)
                .withDuration(200), Map.of()));
        old = json.replaceFirst("(?<row>\\[\\s*\"gammaCa\"\\s*,\\s*17\\s*,\\s*\"[^\"]*\"\\s*,\\s*)0(\\.0)?", "${row}0.3");
        assertThat(old).isNotEqualTo(json).doesNotContain(RULE);
    }

    /** The runs leave before the temporary folder is deleted: Windows does not delete an open file. */
    @AfterEach
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    void theRunsLeave() throws InterruptedException {
        while (runs.stream().anyMatch(simulations::isActive)) {
            Thread.sleep(50);
        }
    }

    @Test
    void byEveryWayInItRunsWithTheRuleOfTheOriginal() throws Exception {
        Map<String, String> original = results(run("{\"scenario\":" + withRule("original") + "}"));
        assertThat(results(run("{\"scenario\":" + withRule("sustained") + "}"))).as("this run tells the two rules apart").isNotEqualTo(original);

        assertThat(results(run("{\"scenario\":" + old + "}"))).as("sent to the API with the run, as pyremoto does").isEqualTo(original);

        String stored = created(post("/api/scenarios").contentType(MediaType.APPLICATION_JSON).content(old), "$.id");
        assertThat(settings(stored)).as("stored as it came").doesNotContainKey(RULE);
        assertThat(results(runStored(stored))).as("stored in the area").isEqualTo(original);

        String imported = created(multipart("/api/scenarios/import").file(new MockMultipartFile("files", "old.json",
                "application/json", old.getBytes(StandardCharsets.UTF_8))), "$.created[0].id");
        assertThat(settings(imported)).as("imported as it came").doesNotContainKey(RULE);
        assertThat(results(runStored(imported))).as("imported from its file").isEqualTo(original);
    }

    /** Opened and saved with every field as the page has it, which is what the button sends when nothing was changed. */
    @Test
    void openedAndSavedUnchangedItSaysOriginalAndKeepsItsResults() throws Exception {
        String id = created(post("/api/scenarios").contentType(MediaType.APPLICATION_JSON).content(old), "$.id");
        Map<String, String> before = results(runStored(id));
        Scenario was = scenario(id);

        Map<String, String> form = form(body(get("/editor/" + id).param("screen", "motoneuron").header("Accept-Language", "en-US")));
        assertThat(form).as("the rule and the level are in the form").containsValue("original").containsValue("0.3");
        MockHttpServletRequestBuilder save = post("/editor/" + id).session(session).with(csrf());
        form.forEach(save::param);
        mvc.perform(save).andExpect(status().is3xxRedirection());

        // the editor writes every setting, with the value it had by default; the results say that none changes
        assertThat(settings(id)).containsEntry(RULE, "original");
        assertThat(cells(scenario(id))).as("nothing else changed").isEqualTo(cells(was));
        assertThat(scenario(id).durationMs()).isEqualTo(was.durationMs()).isEqualTo(200);
        assertThat(results(runStored(id))).isEqualTo(before);
    }

    /** "Edit" on a run of an earlier release makes a copy of what ran: without the rule, as it was. */
    @Test
    void theCopyOfARunOfAnEarlierReleaseRunsAsItRan() throws Exception {
        String now = run("{\"scenario\":" + old + "}");
        String former = repository.create(owner(), codec.fromBytes(old.getBytes(StandardCharsets.UTF_8), Scenario.class), FORMER_ENGINE).runId();

        String editor = mvc.perform(post("/ui/runs/" + former + "/edit-copy").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        String copy = editor.substring(editor.lastIndexOf('/') + 1, editor.indexOf('?'));
        assertThat(settings(copy)).as("as it ran").doesNotContainKey(RULE);
        Matcher notice = Pattern.compile("<div[^>]*\\sid=\"aviso-calcio\"[^>]*>")
                .matcher(body(get("/editor/" + copy).param("screen", "motoneuron").header("Accept-Language", "en-US")));
        assertThat(notice.find()).isTrue();
        assertThat(notice.group()).as("and the editor shows the notice").doesNotContain("hidden");
        assertThat(results(runStored(copy))).isEqualTo(results(now));
    }

    private String withRule(String rule) {
        return text(withSettings(codec.fromBytes(old.getBytes(StandardCharsets.UTF_8), Scenario.class), Map.of(RULE, rule)));
    }

    private static Scenario withSettings(Scenario s, Map<String, String> settings) {
        Map<String, Object> legacy = new LinkedHashMap<>(s.legacy());
        legacy.put("settings", settings);
        return new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), s.durationMs(), s.stepMs(),
                s.engine(), legacy);
    }

    private String text(Scenario scenario) {
        return new String(codec.toBytes(scenario), StandardCharsets.UTF_8);
    }

    private String runStored(String id) throws Exception {
        return run("{\"scenarioId\":\"" + id + "\"}");
    }

    private String run(String request) throws Exception {
        String id = created(post("/api/runs").contentType(MediaType.APPLICATION_JSON).content(request), "$.runId");
        runs.add(id);
        return id;
    }

    /** The digest of the text of each result file of a run, when it ends. */
    private Map<String, String> results(String id) throws Exception {
        long limit = System.nanoTime() + TimeUnit.MINUTES.toNanos(10);
        String status;
        while (!List.of("DONE", "FAILED", "CANCELED").contains(status = JsonPath.read(body(get("/api/runs/" + id)), "$.run.status"))) {
            assertThat(System.nanoTime()).as("the run %s did not end", id).isLessThan(limit);
            Thread.sleep(50);
        }
        assertThat(status).as("the run %s", id).isEqualTo("DONE");
        Map<String, String> digests = new TreeMap<>();
        // only the folder of this run, which has ended: another run of the test may still be renaming its files
        try (Stream<Path> files = Files.list(repository.resultsDir(owner(), id))) {
            files.filter(p -> p.toString().endsWith(".csv.gz")).forEach(p -> digests.put(p.getFileName().toString(), digest(p)));
        }
        assertThat(digests).containsKeys("forca-SOL.csv.gz", "disparos-SOL.csv.gz");
        return digests;
    }

    /** The area of the session of the test, where its runs are. */
    private UserId owner() {
        return new UserId((String) session.getAttribute(CallerResolver.AREA_ATTRIBUTE));
    }

    private static String digest(Path file) {
        try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What the browser sends of the form of the screen: the fields that are not disabled, and the boxes that are ticked. */
    private static Map<String, String> form(String html) {
        Matcher form = Pattern.compile("(?s)<form\\b[^>]*\\sid=\"form-tela\".*?</form>").matcher(html);
        assertThat(form.find()).as("the form of the screen").isTrue();
        Map<String, String> fields = new LinkedHashMap<>();
        Matcher control = Pattern.compile("(?s)<input\\b[^>]*>|<select\\b[^>]*>.*?</select>").matcher(form.group());
        while (control.find()) {
            String tag = control.group().substring(0, control.group().indexOf('>') + 1);
            String name = attribute(tag, "name");
            boolean box = tag.contains("type=\"checkbox\"") || tag.contains("type=\"radio\"");
            if (name == null || tag.matches("(?s).*\\sdisabled\\b.*") || "_csrf".equals(name) || box && !tag.matches("(?s).*\\schecked\\b.*")) {
                continue;
            }
            String value = attribute(tag, "value");
            if (tag.startsWith("<select")) {
                Matcher option = Pattern.compile("<option\\b[^>]*\\sselected\\b[^>]*>").matcher(control.group());
                assertThat(option.find()).as("the choice of %s", name).isTrue();
                value = attribute(option.group(), "value");
            }
            fields.put(name, value == null ? box ? "on" : "" : value);
        }
        return fields;
    }

    private static String attribute(String tag, String name) {
        Matcher m = Pattern.compile("\\s" + name + "=\"([^\"]*)\"").matcher(tag);
        return m.find() ? HtmlUtils.htmlUnescape(m.group(1)) : null;
    }

    private Scenario scenario(String id) throws Exception {
        return codec.fromBytes(body(get("/api/scenarios/" + id)).getBytes(StandardCharsets.UTF_8), Scenario.class);
    }

    private Map<String, Object> settings(String id) throws Exception {
        Map<String, Object> settings = new LinkedHashMap<>();
        if (scenario(id).legacy().get("settings") instanceof Map<?, ?> m) {
            m.forEach((k, v) -> settings.put(String.valueOf(k), v));
        }
        return settings;
    }

    /**
     * The tables, row by row; 200 and 200.0 are the same number. Without the date of the last save, and without the duration, which the
     * scenario has outside the tables: this test shortened it there, and the editor writes the one that counts in both.
     */
    private static Map<String, List<List<Object>>> cells(Scenario scenario) {
        Map<String, List<List<Object>>> cells = new TreeMap<>();
        LegacyJson.toConfig(scenario.legacy()).tables().forEach((name, table) -> {
            List<Integer> left = List.of(table.columns().indexOf("DT_CONFIGURATION"), table.columns().indexOf("CONFIGURATION".equals(name) ? "TFIN" : ""));
            List<List<Object>> rows = new ArrayList<>();
            for (List<Object> row : table.rows()) {
                List<Object> values = new ArrayList<>();
                for (int i = 0; i < row.size(); i++) {
                    if (!left.contains(i)) {
                        values.add(row.get(i) instanceof Number n ? (Object) n.doubleValue() : row.get(i));
                    }
                }
                rows.add(values);
            }
            cells.put(name, rows);
        });
        return cells;
    }

    private String created(org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request, String path)
            throws Exception {
        return JsonPath.read(mvc.perform(request.session(session).with(csrf())).andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.session(session)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
