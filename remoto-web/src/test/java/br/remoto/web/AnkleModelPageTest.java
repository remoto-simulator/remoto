package br.remoto.web;

import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page of the ankle profile (docs/guide/ankle-model/ and docs/guide/pt/ankle-model/, issue #189),
 * which {@code scripts/model-page.mjs} writes from the profile and from the page of the validity
 * matrix, and the mark of the scenarios that use the model: in the file, in the card and in the guide.
 */
class AnkleModelPageTest {

    private static final Path ROOT = Path.of("..");
    private static final Path DOCS = ROOT.resolve("docs");
    private static final String EN = "guide/ankle-model/index.html";
    private static final String PT = "guide/pt/ankle-model/index.html";
    /** The page is about the current version, and lists the scenarios that use it; one on another version waits for issue #194. */
    private static final Map<?, ?> PROFILE = profile("ankle");
    /** The version that the gate tested, whose verdict the page shows. */
    private static final Map<?, ?> TESTED = profile("ankle-3");

    /** The page in the repository is that of the profile as it is: who changes a value builds it again. */
    @Test
    void everyValueOfTheProfileIsInTheTwoPages() throws IOException {
        for (String page : List.of(EN, PT)) {
            String html = read(page);
            assertThat(html).as("%s says it is built, not written", page).contains("built by scripts/model-page.mjs");
            assertThat(html).as("%s: no \"reference model\" before the gate passes", page)
                    .doesNotContain("reference model").doesNotContain("modelo de referência");
            for (Object change : (List<?>) PROFILE.get("tables")) {
                Map<?, ?> set = (Map<?, ?>) ((Map<?, ?>) change).get("set");
                String shown = String.join(", ", set.entrySet().stream()
                        .map(e -> e.getKey() + " " + number(e.getValue())).toList());
                assertThat(html).as("%s: the value %s (run node scripts/model-page.mjs)", page, shown)
                        .contains("<td>" + shown + "</td>");
            }
            for (Object key : ((Map<?, ?>) PROFILE.get("settings")).keySet()) {
                assertThat(html).as("%s: the setting %s", page, key).contains("<code>" + key + "</code>");
            }
            for (Object group : ((Map<?, ?>) PROFILE.get("gate")).keySet()) {
                assertThat(page.equals(PT) || html.contains("<td>" + group + "</td>")).as("%s: %s", page, group).isTrue();
            }
            assertThat(((Map<?, ?>) PROFILE.get("gate")).values()).as("the gate did not test this version, which the page says in fixed words")
                    .allMatch(Objects::isNull);
            assertThat(((Map<?, ?>) TESTED.get("gate")).values()).as("the verdict on the version it tested, in fixed words too")
                    .allMatch("does not pass"::equals);
            assertThat(html).as("%s: the state of the version", page)
                    .contains(page.equals(PT) ? "<b>ainda não foi testada com dados novos</b>" : "<b>has not been tested with new data</b>")
                    .contains(page.equals(PT) ? "com a versão 3, que <b>não passou</b>" : "with version 3, which <b>did not pass</b>");
        }
    }

    /** What the ankle profile is, said where a reader first meets the name: the page, the home, the scenarios, the glossary and the simulator. */
    @Test
    void whatTheProfileIsIsSaidWhereItIsNamed() throws IOException {
        for (String page : List.of(EN, "index.html", "guide/scenarios/index.html", "guide/glossary/index.html")) {
            assertThat(read(page).replaceAll("\\s+", " ")).as(page).contains("set of values").contains("the muscles that move the ankle of a healthy adult");
        }
        for (String page : List.of(PT, "pt/index.html", "guide/pt/scenarios/index.html", "guide/pt/glossary/index.html")) {
            assertThat(read(page).replaceAll("\\s+", " ")).as(page).contains("conjunto de valores").contains("os músculos que movem o tornozelo de um adulto saudável");
        }
        for (String key : List.of("scenarios.main.purpose", "scenario.model.title")) {
            assertThat(bundle("messages.properties").getProperty(key)).as(key).contains("set of values", "the muscles that move the ankle of a healthy adult");
            assertThat(bundle("messages_pt.properties").getProperty(key)).as(key).contains("conjunto de valores", "os músculos que movem o tornozelo de um adulto saudável");
        }
    }

    /** The history of the versions: one line for each file with a number, and version 4 as tried and not adopted. */
    @Test
    void eachVersionOfTheModelHasItsLine() throws IOException {
        List<String> names;
        try (var files = Files.list(ROOT.resolve("scenarios/calibrated/profiles"))) {
            names = files.map(f -> f.getFileName().toString()).filter(n -> n.matches("ankle-\\d+\\.profile\\.json"))
                    .map(n -> n.replace(".profile.json", "")).sorted().toList();
        }
        assertThat(names).contains("ankle-1", "ankle-2", "ankle-3", "ankle-4", "ankle-5");
        for (String page : List.of(EN, PT)) {
            String table = read(page).split("<table class=\"am-versions\">")[1].split("</table>")[0];
            assertThat(found("<code>(ankle-\\d+)</code>", table)).as(page).isEqualTo(names);
        }
        assertThat(read(EN)).contains("Tried and not adopted.");
        assertThat(read(PT)).contains("Tentada e não adotada.");
    }

    /** The title has no version, so the top says which one the page is about, and it is the current one. */
    @Test
    void thePageIsAboutTheCurrentVersion() throws IOException {
        int version = ((Number) PROFILE.get("version")).intValue();
        assertThat(read(EN)).contains("This page describes version " + version + ", the current one")
                .contains("profiles/ankle-" + version + ".profile.json").contains("<table class=\"am-results\">");
        assertThat(read(PT)).contains("Esta página descreve a versão " + version + ", a atual")
                .contains("profiles/ankle-" + version + ".profile.json").contains("<table class=\"am-results\">");
    }

    @Test
    void theNameTheVersionAndTheStatusAreTheSameEverywhere() throws IOException {
        int version = ((Number) PROFILE.get("version")).intValue();
        assertThat(PROFILE.get("status")).as("the state of the page, and what the Portuguese says").isEqualTo("under test");
        String englishName = String.valueOf(PROFILE.get("name"));
        String portugueseName = "Perfil do tornozelo do ReMoto";
        assertThat(read(EN)).contains("<title>" + englishName + "</title>", "<h1>" + englishName + "</h1>");
        assertThat(read(PT)).contains("<title>" + portugueseName + "</title>", "<h1>" + portugueseName + "</h1>");
        assertThat(bundle("messages.properties").getProperty("scenario.model")).isEqualTo(englishName + ", version {0}, under test");
        assertThat(bundle("messages_pt.properties").getProperty("scenario.model")).isEqualTo(portugueseName + ", versão {0}, em teste");
        assertThat(read("index.html").replaceAll("\\s+", " ")).as("the home")
                .contains("<a href=\"guide/ankle-model/\">" + englishName + "</a>");
        assertThat(read("pt/index.html").replaceAll("\\s+", " ")).as("the home in Portuguese")
                .contains("<a href=\"../guide/pt/ankle-model/\">p" + portugueseName.substring(1) + "</a>");

        // the scenarios: those of the catalog and those marked in the guide are the same, each with its version, and the page
        // has the ones of its own version
        Map<String, PublicScenarioCatalog.Origin> origins =
                new PublicScenarioCatalog(new DataLayout(ROOT.resolve("data"), ROOT.resolve("scenarios")), new JsonCodec())
                        .origins();
        List<String> using = origins.entrySet().stream().filter(e -> e.getValue().model() != null)
                .map(Map.Entry::getKey).sorted().toList();
        assertThat(using).as("the scenarios that use the model").isNotEmpty();
        for (String id : using) {
            assertThat(origins.get(id).model().name() + ", " + origins.get(id).model().status()).as(id).isEqualTo(englishName + ", under test");
        }
        List<String> current = using.stream().filter(id -> origins.get(id).model().version() == version).toList();
        for (String[] page : new String[][] {{EN, "guide/scenarios/index.html", englishName + ", version %d, under test"},
                {PT, "guide/pt/scenarios/index.html", portugueseName + ", versão %d, em teste"}}) {
            assertThat(found("<b><a href=\"\\.\\./scenarios/#([^\"]+)\">", read(page[0]))).as(page[0]).isEqualTo(current);
            String mark = "(?s)<li id=\"([^\"]+)\">\\s*<b>[^\\n]*</b>\\s*<i>[^\\n]*<a href=\"\\.\\./ankle-model/\">";
            assertThat(found(mark, read(page[1]))).as(page[1]).isEqualTo(using);
            for (int of : using.stream().mapToInt(id -> origins.get(id).model().version()).distinct().toArray()) {
                assertThat(found(mark + Pattern.quote(page[2].formatted(of)) + "</a></i>", read(page[1]))).as("%s, version %d", page[1], of)
                        .isEqualTo(using.stream().filter(id -> origins.get(id).model().version() == of).toList());
            }
        }
    }

    @Test
    void everyLinkInsideTheSiteLeadsSomewhere() throws IOException {
        for (String page : List.of(EN, PT)) {
            Path folder = DOCS.resolve(page).getParent();
            for (String href : found("href=\"([^\"#:]*(?:#[^\"]*)?)\"", read(page))) {
                String[] parts = href.split("#", 2);
                Path target = parts[0].isEmpty() ? DOCS.resolve(page) : folder.resolve(parts[0]).normalize();
                if (DOCS.normalize().relativize(target.normalize()).startsWith("simulator")) {
                    continue; // served by the application, not by docs/
                }
                Path file = Files.isDirectory(target) ? target.resolve("index.html") : target;
                assertThat(file).as("%s: the link %s", page, href).exists();
                if (parts.length == 2) {
                    assertThat(Files.readString(file, StandardCharsets.UTF_8)).as("%s: the place %s", page, href)
                            .contains(" id=\"" + parts[1] + "\"");
                }
            }
        }
    }

    private static Map<?, ?> profile(String name) {
        return new JsonCodec().read(ROOT.resolve("scenarios/calibrated/profiles/" + name + ".profile.json"), Map.class);
    }

    private static String number(Object value) {
        return value instanceof Double d && d == Math.rint(d) ? String.valueOf(d.longValue()) : String.valueOf(value);
    }

    private static List<String> found(String pattern, String html) {
        return Pattern.compile(pattern).matcher(html).results().map(r -> r.group(1)).sorted().distinct().toList();
    }

    private static Properties bundle(String name) throws IOException {
        Properties p = new Properties();
        try (var in = Files.newBufferedReader(Path.of("src/main/resources", name), StandardCharsets.UTF_8)) {
            p.load(in);
        }
        return p;
    }

    private static String read(String page) throws IOException {
        return Files.readString(DOCS.resolve(page), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
