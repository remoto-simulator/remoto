package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page of the validity matrix (docs/guide/validity/ and docs/guide/pt/validity/, issue #175), as
 * the release left it in the repository: {@code scripts/validity-page.mjs} writes it from the section
 * "The validity matrix" of MODEL-NOTES.md, and nobody edits it by hand. Like the search index, it is
 * the page of the version online, so it is not compared with the MODEL-NOTES.md of this commit; what
 * is guarded is that the two languages carry the same rows, that the filter counts what is there,
 * that every link leads somewhere, and that the site, the guide and the manual point to the page.
 * {@link ValidityMatrixTest} guards, at every commit, that the next release can build it.
 *
 * <p>The filter is run by the browser and there is no browser in this build. Checked once in one, on
 * a server started from this tree (22/12/2026): in English and in Portuguese, at 1024 and 375 px, the
 * 123 rows, a status alone (14 rows open), two statuses, a status with two words of text (5 rows),
 * the filter kept in the address and read from it, the button that clears it; and the anchors of the
 * 48 sections the page linked were among those GitHub gives the headings of MODEL-NOTES.md.
 *
 * <p>The address of each row, checked the same way and on the same day, with the index built from
 * this tree and 125 rows: the search of the site finds a row by a word of its measure (rows 61, 122
 * and 123, which as the text of one section were past what the index keeps), from another page and
 * from the page itself, in both languages; the row opens just under the top bar and marked, at 1024
 * and at 375 px; and a filter chosen after that takes the row out of the address.
 */
class ValidityPageTest {

    private static final Path ROOT = Path.of("..");
    private static final Path DOCS = ROOT.resolve("docs");
    private static final String EN = "guide/validity/index.html";
    private static final String PT = "guide/pt/validity/index.html";
    private static final List<String> KEYS =
            List.of("reproduces", "does-not-reproduce", "open", "absent", "not-checked");
    private static final List<String> ORIGINS = List.of("chosen", "source-already-used", "only-compared");
    private static final String REPOSITORY = "https://github.com/remoto-simulator/remoto/";

    private static final Pattern ROW =
            Pattern.compile("(?s)<li class=\"vm-row\" id=\"([^\"]*)\" data-status=\"([^\"]*)\"(?: data-origin=\"([^\"]*)\")?>(.*?)</li>");
    private static final Pattern PLACE = Pattern.compile(" id=\"([^\"]*)\"");
    private static final Pattern MEASURE = Pattern.compile("(?s)<p class=\"vm-measure\"[^>]*>(.*?)</p>");
    private static final Pattern MARKS = Pattern.compile("(?s)<p class=\"vm-status\">(.*?)</p>");
    private static final Pattern MARK = Pattern.compile("class=\"vm-st vm-st-([a-z-]+)\"");
    private static final Pattern ORIGIN_MARK = Pattern.compile("class=\"vm-or vm-or-([a-z-]+)\"");
    private static final Pattern HREF = Pattern.compile("href=\"([^\"]*)\"");

    private record Row(String id, List<String> statuses, List<String> origins, String measure) {
    }

    @Test
    void theTwoLanguagesCarryTheSameRows() throws IOException {
        List<Row> english = rows(EN);
        List<Row> portuguese = rows(PT);
        assertThat(english).as("the rows of %s", EN).isNotEmpty();
        assertThat(portuguese).as("the rows stay in English in both pages, in the same order").isEqualTo(english);
        for (String page : List.of(EN, PT)) {
            String html = read(page);
            assertThat(html).as("%s says it is built, not written", page).contains("built by scripts/validity-page.mjs");
            assertThat(html).as("%s loads the filter and its style", page)
                    .contains("assets/validity.js\" defer></script>").contains("assets/validity.css\">");
            assertThat(html).as("%s: without the script every row is shown and the filter is not", page)
                    .containsPattern("<form class=\"vm-filter\" id=\"vm-filter\"[^>]* hidden>")
                    .doesNotContainPattern("<li class=\"vm-row\"[^>]* hidden");
        }
        assertThat(read(PT)).as("the Portuguese page says its rows are in English")
                .contains("<p class=\"vm-measure\" lang=\"en\">");
    }

    @Test
    void everyRowHasItsStatusesAndTheFilterCountsThem() throws IOException {
        for (String page : List.of(EN, PT)) {
            String html = read(page);
            List<Row> rows = rows(page);
            for (Row row : rows) {
                assertThat(row.statuses).as("%s, statuses of the row \"%s\"", page, row.measure)
                        .isNotEmpty().isSubsetOf(KEYS).doesNotHaveDuplicates();
            }
            for (String key : KEYS) {
                Matcher box = Pattern.compile("<input type=\"checkbox\" name=\"status\" value=\"" + key
                        + "\"><span class=\"vm-st vm-st-" + key + "\">[^<]+</span><span class=\"vm-n\">(\\d+)</span>")
                        .matcher(html);
                assertThat(box.find()).as("%s: the box of the status %s", page, key).isTrue();
                assertThat(Long.parseLong(box.group(1))).as("%s: the rows the filter says are %s", page, key)
                        .isEqualTo(rows.stream().filter(row -> row.statuses.contains(key)).count());
            }
        }
        String js = Files.readString(DOCS.resolve("assets/validity.js"), StandardCharsets.UTF_8);
        assertThat(js).as("the script reads what the page writes")
                .contains("vm-filter").contains("vm-rows").contains("vm-count").contains("vm-none")
                .contains("'status'").contains("'origin'").contains("getAttribute('data-' + name)");
    }

    /**
     * The origin of a row, chosen, of a source already used or only compared, and its boxes in the filter
     * beside those of the status. The page of 4.14.0 has none: while it is the one in the repository this
     * says nothing, and from the next release on both languages have it.
     */
    @Test
    void fromTheReleaseThatHasTheOriginTheFilterCountsIt() throws IOException {
        for (String page : List.of(EN, PT)) {
            String html = read(page);
            List<Row> rows = rows(page);
            boolean has = html.contains("name=\"origin\"");
            assertThat(rows.stream().anyMatch(row -> !row.origins.isEmpty()))
                    .as("%s: the rows have an origin where the filter has its boxes", page).isEqualTo(has);
            for (Row row : rows) {
                assertThat(row.origins).as("%s, origins of the row \"%s\"", page, row.measure)
                        .isSubsetOf(ORIGINS).doesNotHaveDuplicates();
            }
            for (String key : has ? ORIGINS : List.<String>of()) {
                Matcher box = Pattern.compile("<input type=\"checkbox\" name=\"origin\" value=\"" + key
                        + "\"><span class=\"vm-or vm-or-" + key + "\">[^<]+</span><span class=\"vm-n\">(\\d+)</span>")
                        .matcher(html);
                assertThat(box.find()).as("%s: the box of the origin %s", page, key).isTrue();
                assertThat(Long.parseLong(box.group(1))).as("%s: the rows the filter says are %s", page, key)
                        .isEqualTo(rows.stream().filter(row -> row.origins.contains(key)).count());
            }
        }
        assertThat(Files.readString(DOCS.resolve("assets/validity.css"), StandardCharsets.UTF_8))
                .as("the marks of the origins have their style").contains(".vm-or {");
    }

    /**
     * Each row has an address of its own in the page, "row-" and its measure, the same in both
     * languages: it is where the search of the site sends who looks for a measure, since each row is
     * an entry of the index ({@code scripts/search-index.mjs}; {@link SearchIndexTest}). The two
     * scripts read how a row is written from one place, {@code scripts/validity-rows.mjs}.
     */
    @Test
    void everyRowHasAnAddressOfItsOwn() throws IOException {
        for (String page : List.of(EN, PT)) {
            String html = read(page);
            List<Row> rows = rows(page);
            assertThat((int) Pattern.compile("<li class=\"vm-row\"").matcher(html).results().count())
                    .as("%s: every row is read with its address and its statuses", page).isEqualTo(rows.size());
            for (Row row : rows) {
                assertThat(row.id).as("%s: the address of the row \"%s\"", page, row.measure)
                        .matches("row-[a-z0-9]+(-[a-z0-9]+)*");
            }
            List<String> places = new ArrayList<>();
            Matcher place = PLACE.matcher(html);
            while (place.find()) {
                places.add(place.group(1));
            }
            assertThat(places).as("%s: no two places of the page have the same name", page).doesNotHaveDuplicates();
        }
        assertThat(Files.readString(DOCS.resolve("assets/validity.css"), StandardCharsets.UTF_8))
                .as("the row the address names is marked").contains(".vm-row:target");
        for (String script : List.of("scripts/validity-page.mjs", "scripts/search-index.mjs")) {
            assertThat(Files.readString(ROOT.resolve(script), StandardCharsets.UTF_8))
                    .as("%s reads how a row is written from scripts/validity-rows.mjs", script)
                    .contains("from './validity-rows.mjs'").contains("matrixRows(");
        }
        assertThat(ROOT.resolve("scripts/validity-rows.mjs")).exists();
    }

    @Test
    void everyLinkOfThePageLeadsSomewhere() throws IOException {
        Pattern blob = Pattern.compile(Pattern.quote(REPOSITORY) + "blob/([^/]+)/([^#]+)(#[\\p{L}\\p{M}\\p{N}_-]+)?");
        for (String page : List.of(EN, PT)) {
            String html = read(page);
            Path folder = DOCS.resolve(page).getParent();
            Set<String> references = new TreeSet<>();
            Matcher link = HREF.matcher(html);
            while (link.find()) {
                String href = link.group(1);
                if (href.startsWith("#")) {
                    assertThat(html).as("%s: the place %s", page, href).contains(" id=\"" + href.substring(1) + "\"");
                } else if (href.startsWith(REPOSITORY)) {
                    String rest = href.substring(REPOSITORY.length());
                    if (rest.startsWith("blob/")) {
                        Matcher file = blob.matcher(href);
                        assertThat(file.matches()).as("%s: the link %s", page, href).isTrue();
                        references.add(file.group(1));
                        assertThat(ROOT.resolve(file.group(2))).as("%s: the file of %s", page, href).exists();
                        if (file.group(2).equals("MODEL-NOTES.md") || file.group(2).startsWith("docs/model-notes/")) {
                            assertThat(file.group(3)).as("%s: a link to the model notes goes to a section: %s", page, href)
                                    .isNotNull();
                        }
                    } else {
                        // an issue, or where the footer sends a question
                        assertThat(rest).as("%s: the link %s", page, href).matches("issues/\\d+|discussions");
                    }
                } else if (!href.contains(":")) {
                    Path target = folder.resolve(href.replaceFirst("#.*$", "")).normalize();
                    if (DOCS.normalize().relativize(target).startsWith("simulator")) {
                        continue; // served by the application, not by docs/
                    }
                    assertThat(Files.isDirectory(target) ? target.resolve("index.html") : target)
                            .as("%s: the link %s", page, href).exists();
                }
            }
            // the page of a release links the text of that release; "master" is the development branch
            references.remove("master");
            assertThat(references).as("%s links one version of the repository besides master", page)
                    .hasSizeLessThanOrEqualTo(1).allMatch(reference -> reference.matches("v\\d+\\.\\d+\\.\\d+"));
        }
    }

    @Test
    void theSiteTheGuideAndTheManualPointToThePage() throws IOException {
        assertThat(read("index.html")).as("the home").contains("<a href=\"guide/validity/\">validity matrix</a>");
        assertThat(read("pt/index.html")).as("the home in Portuguese")
                .contains("<a href=\"../guide/pt/validity/\">matriz de validade</a>");
        assertThat(read("guide/scenarios/index.html")).as("the scenarios, where the matrix is cited")
                .contains("<a href=\"../validity/\">validity matrix</a>");
        assertThat(read("guide/pt/scenarios/index.html")).as("the scenarios in Portuguese")
                .contains("<a href=\"../validity/\">matriz de validade</a>");
        assertThat(Files.readString(ROOT.resolve("scripts/docs-pdf/en/01-introduction.md"), StandardCharsets.UTF_8))
                .as("the manual").contains("{{site}}guide/validity/");
        assertThat(Files.readString(ROOT.resolve("scripts/docs-pdf/pt/01-apresentacao.md"), StandardCharsets.UTF_8))
                .as("the manual in Portuguese").contains("{{site}}guide/pt/validity/");
    }

    private static List<Row> rows(String page) throws IOException {
        List<Row> rows = new ArrayList<>();
        Matcher row = ROW.matcher(read(page));
        while (row.find()) {
            Matcher measure = MEASURE.matcher(row.group(4));
            assertThat(measure.find()).as("%s: a row has its measure", page).isTrue();
            Matcher marks = MARKS.matcher(row.group(4));
            assertThat(marks.find()).as("%s: the row \"%s\" has its status", page, measure.group(1)).isTrue();
            List<String> marked = new ArrayList<>();
            Matcher mark = MARK.matcher(marks.group(1));
            while (mark.find()) {
                marked.add(mark.group(1));
            }
            List<String> statuses = List.of(row.group(2).split(" "));
            assertThat(marked).as("%s: the marks of the row \"%s\" are its statuses", page, measure.group(1))
                    .isEqualTo(statuses);
            List<String> origins = row.group(3) == null || row.group(3).isEmpty() ? List.of() : List.of(row.group(3).split(" "));
            assertThat(ORIGIN_MARK.matcher(row.group(4)).results().map(found -> found.group(1)).toList())
                    .as("%s: the marks of the row \"%s\" are its origins", page, measure.group(1)).isEqualTo(origins);
            rows.add(new Row(row.group(1), statuses, origins, measure.group(1)));
        }
        return rows;
    }

    private static String read(String page) throws IOException {
        Path file = DOCS.resolve(page);
        assertThat(file).as("the page %s, which scripts/validity-page.mjs writes", page).exists();
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
