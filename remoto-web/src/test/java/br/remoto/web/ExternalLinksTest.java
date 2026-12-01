package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A link that leaves ReMoto (GitHub, Zenodo, a DOI, a paper) opens in a new tab, on the site, in the
 * guide, in the simulator and on the page of the API (asked by the user, 01/12/2026): the page of
 * ReMoto stays open behind it. A link inside ReMoto (the site, the guide, the simulator) stays in the
 * tab. {@code rel="noopener"} goes with it, so the new page cannot reach back into this one.
 *
 * <p>The pages are read as files. A failure names the file and the link that opens in the same tab.
 */
class ExternalLinksTest {

    private static final Pattern EXTERNAL = Pattern.compile("<a\\b[^>]*?\\bhref=\"https?://[^\"]*\"[^>]*?>");

    @Test
    void everyLinkThatLeavesReMotoOpensInANewTab() throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> docs = Files.walk(Path.of("..", "docs"))) {
            docs.filter(p -> p.toString().endsWith(".html")).forEach(files::add);
        }
        try (Stream<Path> templates = Files.list(Path.of("src", "main", "resources", "templates"))) {
            templates.filter(p -> p.toString().endsWith(".html")).forEach(files::add);
        }
        files.add(Path.of("src", "main", "java", "br", "remoto", "web", "api", "SwaggerUiBranding.java"));
        assertThat(files).as("the pages of the site and the templates").hasSizeGreaterThan(12);

        List<String> sameTab = new ArrayList<>();
        int links = 0;
        for (Path file : files) {
            Matcher a = EXTERNAL.matcher(Files.readString(file, StandardCharsets.UTF_8));
            while (a.find()) {
                links++;
                if (!a.group().contains("target=\"_blank\"") || !a.group().contains("rel=\"noopener")) {
                    sameTab.add(file + ": " + a.group());
                }
            }
        }
        assertThat(links).as("the site links to GitHub, Zenodo and the papers").isGreaterThan(200);
        assertThat(sameTab).as("links that leave ReMoto in the same tab").isEmpty();

        // the simulator writes its link to GitHub from a message, not as a literal address
        String fragments = Files.readString(Path.of("src", "main", "resources", "templates", "fragments.html"),
                StandardCharsets.UTF_8);
        assertThat(fragments).containsPattern(
                "th:href=\"#\\{nav\\.repository\\.url\\}\"[^>]*target=\"_blank\" rel=\"noopener\"");
        String api = Files.readString(Path.of("src", "main", "java", "br", "remoto", "web", "api", "SwaggerUiBranding.java"),
                StandardCharsets.UTF_8);
        assertThat(api).contains("<a href=\"%9$s\" target=\"_blank\" rel=\"noopener\">");
    }
}
