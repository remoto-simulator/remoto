package br.remoto.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Where the mark (the logo and the name of ReMoto) leads. In the screens of the simulator (its home
 * page, the editor and the page of an error) it leads to the home page of the simulator, in the
 * language of the page (asked by the user, 01/12/2026: it led to the site, and the user expected
 * the simulator). In the page of the API it still leads to the site, as in the site and the guide.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class MarcaTest {

    private static final Path TEMPLATES = Path.of("src", "main", "resources", "templates");

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
    }

    @Autowired
    MockMvc mvc;

    /**
     * Under the path of the simulator, as it is served: a failure means the mark of the simulator
     * leads somewhere else again, such as the site ({@code /} or {@code /pt/}).
     */
    @Test
    void theMarkOfTheSimulatorLeadsToItsHomePage() throws Exception {
        for (String language : new String[] {"en", "pt-BR"}) {
            String html = mvc.perform(get("/simulator/").contextPath("/simulator")
                            .header(HttpHeaders.ACCEPT_LANGUAGE, language))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(mark(html)).as("the mark of the simulator in %s", language).isEqualTo("/simulator/");
        }
    }

    /** The editor and the page of an error write the mark as the home page does. */
    @Test
    void theEditorAndThePageOfAnErrorToo() throws IOException {
        for (String page : new String[] {"index.html", "editor.html", "error.html"}) {
            String html = Files.readString(TEMPLATES.resolve(page), StandardCharsets.UTF_8);
            Matcher link = Pattern.compile("<a th:href=\"([^\"]*)\" class=\"(?:marca )?marca-link\" th:title=\"([^\"]*)\"")
                    .matcher(html);
            assertThat(link.find()).as("%s has the mark", page).isTrue();
            assertThat(link.group(1)).as("the mark of %s leads to the root of the simulator", page).isEqualTo("@{/}");
            assertThat(link.group(2)).as("and says so").isEqualTo("#{nav.simulator.home.title}");
        }
    }

    @Test
    void theMarkOfThePageOfTheApiLeadsToTheSite() throws Exception {
        assertThat(mark(page("/swagger-ui/index.html", "en"))).isEqualTo("/");
        assertThat(mark(page("/swagger-ui/index.html", "pt-BR"))).isEqualTo("/pt/");
    }

    private String page(String path, String language) throws Exception {
        return mvc.perform(get(path).header(HttpHeaders.ACCEPT_LANGUAGE, language))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** The href of the first mark of the page (the one with the logo and the name). */
    private static String mark(String html) {
        Matcher m = Pattern.compile("<a[^>]*class=\"(?:marca marca-link|remoto-marca)\"[^>]*href=\"([^\"]*)\"")
                .matcher(html);
        if (!m.find()) {
            m = Pattern.compile("<a[^>]*href=\"([^\"]*)\"[^>]*class=\"(?:marca marca-link|remoto-marca)\"")
                    .matcher(html);
            assertThat(m.find()).as("the mark is in the HTML").isTrue();
        }
        return m.group(1);
    }
}
