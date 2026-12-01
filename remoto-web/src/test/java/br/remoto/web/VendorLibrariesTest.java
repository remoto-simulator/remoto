package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * uPlot and htmx are served by the simulator from {@code static/vendor}, not from a CDN (Phase 5,
 * "robustness": without the CDN there was no chart and no list, offline, behind a firewall that
 * blocks third-party domains, or from an archived release).
 *
 * <p>The page keeps the SRI hash of each file, the hash of the file published on npm that the copy
 * was checked against. If the copy changes by one byte (a checkout that converts line endings, an
 * edit), the browser refuses it and the page loses its charts or its lists: this test fails first.
 */
class VendorLibrariesTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Pattern VENDOR_TAG = Pattern.compile(
            "@\\{/(vendor/[^}]+)}\"[^>]*?\\sintegrity=\"sha384-([A-Za-z0-9+/=]+)\"");

    @Test
    void everyVendorFileMatchesTheHashThePageDeclares() throws IOException, NoSuchAlgorithmException {
        String page = Files.readString(RESOURCES.resolve("templates/index.html"), StandardCharsets.UTF_8);
        Map<String, String> declared = new LinkedHashMap<>();
        Matcher m = VENDOR_TAG.matcher(page);
        while (m.find()) {
            declared.put(m.group(1), m.group(2));
        }
        assertThat(declared.keySet()).as("index.html loads uPlot (script and style) and htmx from static/vendor")
                .containsExactlyInAnyOrder("vendor/uplot-1.6.32/uPlot.min.css",
                        "vendor/uplot-1.6.32/uPlot.iife.min.js", "vendor/htmx-2.0.11/htmx.min.js");
        for (var e : declared.entrySet()) {
            byte[] bytes = Files.readAllBytes(RESOURCES.resolve("static").resolve(e.getKey()));
            String actual = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-384").digest(bytes));
            assertThat(actual).as("%s is byte for byte the published file whose hash index.html declares; a"
                    + " different copy is refused by the browser", e.getKey()).isEqualTo(e.getValue());
        }
    }

    /** No template loads a script or a style from another origin: the page must work without one. */
    @Test
    void noTemplateLoadsCodeFromAnotherOrigin() throws IOException {
        Pattern external = Pattern.compile("<(script|link)[^>]*\\s(src|href)=\"(https?:)?//", Pattern.CASE_INSENSITIVE);
        try (Stream<Path> templates = Files.list(RESOURCES.resolve("templates"))) {
            for (Path t : templates.filter(p -> p.toString().endsWith(".html")).toList()) {
                String html = Files.readString(t, StandardCharsets.UTF_8);
                Matcher m = external.matcher(html);
                assertThat(m.find()).as("%s loads %s from another origin", t.getFileName(),
                        m.find(0) ? html.substring(m.start(), Math.min(html.length(), m.start() + 120)) : "").isFalse();
            }
        }
    }

    /** The licences travel with the copies (uPlot: MIT; htmx: Zero-Clause BSD). */
    @Test
    void eachLibraryCarriesItsLicence() {
        assertThat(RESOURCES.resolve("static/vendor/uplot-1.6.32/LICENSE")).as("uPlot is MIT").exists();
        assertThat(RESOURCES.resolve("static/vendor/htmx-2.0.11/LICENSE")).as("htmx is 0BSD").exists();
    }
}
