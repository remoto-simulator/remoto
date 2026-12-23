package br.remoto.web.security;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Content-Security-Policy ({@link ContentSecurityPolicy}): it is on every kind of response of
 * the simulator, it allows no inline code, and the pages carry none, those of the simulator and
 * those of the descriptive site in {@code docs/} (its header is checked in SiteIntegrationTest).
 *
 * <p>The header alone proves little: a page with an inline script under {@code script-src 'self'}
 * is not refused by the server, it just stops working in the browser, with a line in the console
 * that no test reads. So the pages are checked too, rendered and as templates, for the three
 * things the policy refuses: a {@code <script>} without {@code src}, an {@code on*} attribute and
 * a {@code style} attribute or element.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ContentSecurityPolicyIntegrationTest {

    private static final String HEADER = ContentSecurityPolicy.HEADER;

    private static final Path TEMPLATES = Path.of("src", "main", "resources", "templates");

    private static final Path SITE = Path.of("..", "docs");

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    MockMvc mvc;

    private final HttpClient http = HttpClient.newHttpClient();

    /**
     * Through the real server, under the real context path: a page, a static file, the script
     * built per request, the API, the page of an error and Swagger UI. A failure means a kind of
     * response left the filter chain without the policy, or the policy was loosened.
     */
    @Test
    void everyKindOfResponseCarriesThePolicy() throws Exception {
        for (String path : List.of("/simulator/", "/simulator/pt/", "/simulator/js/app.js", "/simulator/css/app.css",
                "/simulator/js/i18n.js", "/simulator/api/scenarios/public", "/simulator/v3/api-docs",
                "/simulator/swagger-ui/index.html", "/simulator/no-such-page")) {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertThat(response.headers().firstValue(HEADER))
                    .as("%s (status %d) must carry the Content-Security-Policy", path, response.statusCode())
                    .hasValue(ContentSecurityPolicy.POLICY);
        }
    }

    /**
     * What the policy is for: no inline code at all, and nothing loaded from another origin. A
     * failure means someone added {@code 'unsafe-inline'}, {@code 'unsafe-eval'} or a host to make
     * a page work; the page should move its code to a file instead (see ContentSecurityPolicy).
     */
    @Test
    void thePolicyAllowsNoInlineCode() {
        assertThat(ContentSecurityPolicy.POLICY.split("; "))
                .contains("default-src 'self'", "script-src 'self'", "style-src 'self'", "object-src 'none'",
                        "base-uri 'self'", "form-action 'self'", "frame-ancestors 'none'");
        assertThat(ContentSecurityPolicy.POLICY)
                .doesNotContain("unsafe-inline").doesNotContain("unsafe-eval").doesNotContain("http")
                .doesNotContain("*");
    }

    /**
     * The home page, the editor screens with the figures that follow the form (Stimulation,
     * Injected Current, Joint, Synapse with its pathways, and the structure on Scenario) and
     * Swagger UI, rendered. A failure names the page and the inline code that the browser will
     * refuse.
     */
    @Test
    void theRenderedPagesCarryNoInlineCode() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = createScenario(session);
        assertNoInlineCode("home", page(get("/"), session));
        for (String screen : List.of("general", "stimulation", "injectedCurrent", "joint", "synapse")) {
            MockHttpServletResponse response = mvc.perform(get("/editor/" + id).param("screen", screen).session(session))
                    .andExpect(status().isOk()).andReturn().getResponse();
            assertThat(response.getHeader(HEADER)).as("editor, %s", screen).isEqualTo(ContentSecurityPolicy.POLICY);
            assertNoInlineCode("editor, " + screen, response.getContentAsString(StandardCharsets.UTF_8));
        }
        String swagger = page(get("/swagger-ui/index.html"), session);
        assertNoInlineCode("Swagger UI", swagger);
        assertThat(swagger).as("the branding of Swagger UI comes from files")
                .contains("css/swagger-ui-branding.css").contains("js/swagger-ui-branding.js");
    }

    /**
     * Swagger UI draws its page in the browser, so the check of the HTML above cannot see this: the
     * logo of its top bar is an SVG with a {@code <style>} element, which {@code style-src 'self'}
     * refuses (one violation in the console on every visit, seen on 04/12/2026). The layout without
     * the bar ({@code springdoc.swagger-ui.layout}) does not draw it. A failure means the layout
     * went back to the one with the bar.
     */
    @Test
    void swaggerUiDoesNotDrawItsTopBar() throws Exception {
        String initializer = page(get("/swagger-ui/swagger-initializer.js"), new MockHttpSession());
        assertThat(initializer).as("the layout of Swagger UI").contains("\"BaseLayout\"")
                .doesNotContain("\"StandaloneLayout\"");
    }

    /**
     * The figures of the editor were checked on the screens above; these are the scripts they
     * moved to. A failure means a figure lost its code, which the rendered page alone would not
     * show: the figure is still drawn, it just no longer follows the form.
     */
    @Test
    void theFiguresOfTheEditorLoadTheirCodeFromFiles() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = createScenario(session);
        String editor = page(get("/editor/" + id).param("screen", "stimulation"), session);
        assertThat(editor).contains("src=\"/js/figuras-editor.js\"").contains("src=\"/js/editor.js\"")
                .contains("id=\"esquema-estimulo\"");
        String figures = page(get("/js/figuras-editor.js"), session);
        for (String figure : List.of("esquema-estimulo", "previa-corrente", "esquema-articulacao", "esquema-vias")) {
            assertThat(figures).as("the code of the figure #%s", figure).contains("getElementById('" + figure + "')");
        }
    }

    /**
     * Every template, including the fragments and screens no test above renders. A failure names
     * the file and the inline code that the browser will refuse under the policy.
     */
    @Test
    void theTemplatesCarryNoInlineCode() throws IOException {
        List<Path> templates;
        try (Stream<Path> files = Files.list(TEMPLATES)) {
            templates = files.filter(f -> f.toString().endsWith(".html")).toList();
        }
        assertThat(templates).as("the templates are found from the module directory").isNotEmpty();
        for (Path template : templates) {
            assertNoInlineCode(template.getFileName().toString(), Files.readString(template, StandardCharsets.UTF_8));
        }
    }

    /**
     * The pages of the site, which the same policy covers (SiteConfig): the home pages with the
     * crosshair of the recording, the guide in both languages and the 404. A failure names the file
     * and the inline code that the browser will refuse; the code goes to {@code docs/assets} and the
     * values it needs to {@code data-*} attributes, as lang.js and recording.js do.
     */
    @Test
    void theSitePagesCarryNoInlineCode() throws IOException {
        List<Path> pages;
        try (Stream<Path> files = Files.walk(SITE)) {
            pages = files.filter(f -> f.toString().endsWith(".html")).sorted().toList();
        }
        assertThat(pages).as("the pages of the site are found from the module directory")
                .contains(SITE.resolve("index.html"), SITE.resolve("404.html"), SITE.resolve(Path.of("pt", "index.html")));
        for (Path page : pages) {
            assertNoInlineCode(SITE.relativize(page).toString(), Files.readString(page, StandardCharsets.UTF_8));
        }
    }

    /** A script without src, except a data block ({@code type="application/json"}), which is not run. */
    private static final Pattern INLINE_SCRIPT =
            Pattern.compile("<script(?![^>]*\\s(?:th:)?src=)(?![^>]*\\stype=\"application/json\")[^>]*>");
    private static final Pattern HANDLER = Pattern.compile("<[a-zA-Z][^>]*?\\s(?:th:)?on[a-z]+\\s*=");
    private static final Pattern STYLE = Pattern.compile("<style[\\s>]|<[a-zA-Z][^>]*?\\s(?:th:)?style\\s*=");

    private static void assertNoInlineCode(String where, String html) {
        List<String> found = new ArrayList<>();
        for (Pattern p : List.of(INLINE_SCRIPT, HANDLER, STYLE)) {
            Matcher m = p.matcher(html);
            while (m.find()) {
                found.add(m.group().length() > 120 ? m.group().substring(0, 120) + "…" : m.group());
            }
        }
        assertThat(found).as("%s: inline code that the Content-Security-Policy refuses", where).isEmpty();
    }

    private String page(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                        MockHttpSession session) throws Exception {
        MockHttpServletResponse response = mvc.perform(request.session(session))
                .andExpect(status().isOk()).andReturn().getResponse();
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    private String createScenario(MockHttpSession session) throws Exception {
        Scenario base = new JsonCodec().read(Path.of("..", "scenarios", "legacy-full-model.json"), Scenario.class);
        String body = new String(new JsonCodec().toBytes(base), StandardCharsets.UTF_8);
        String created = mvc.perform(post("/api/scenarios").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(created, "$.id");
    }
}
