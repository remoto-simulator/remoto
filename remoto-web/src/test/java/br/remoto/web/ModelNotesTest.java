package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The model notes, one file per theme in docs/model-notes/ (issue #177, step 3). Until 22/12/2026
 * they were one file of 9828 lines, and hundreds of comments, tests, scenarios and texts cite its
 * sections by number: "section 15.2 of MODEL-NOTES.md". The numbers did not change, and
 * MODEL-NOTES.md keeps an index that leads from each one to its file. What is guarded here is that
 * such a citation still leads somewhere: a number belongs to one section only, the index has every
 * section at its address, and every section the repository cites exists.
 *
 * <p>The index is written by {@code node scripts/model-notes.mjs}; its rules are said again here in
 * Java, so that {@code ./mvnw test} sees them without Node.
 */
class ModelNotesTest {

    private static final Path ROOT = Path.of("..");
    private static final String NOTES = "MODEL-NOTES.md";
    private static final String FOLDER = "docs/model-notes";
    private static final String FOUND = "**What was found**";
    private static final String CHANGES = "**What it changes for who uses the model**";

    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.*?)\\s*$");
    private static final Pattern FENCE = Pattern.compile("\\s*(```|~~~)");
    private static final Pattern NUMBERED = Pattern.compile("^(\\d+(?:\\.\\d+)*)\\.?\\s.*");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)*");

    /** Folders of what is built or fetched, not written: nothing in them is a citation of this repository. */
    private static final Set<String> SKIPPED = Set.of(".git", ".idea", ".vscode", ".claude", "target", "target-ide",
            "node_modules", "downloads", "__pycache__", ".pytest_cache", ".venv", "vendor", "runs", "data");
    private static final Set<String> TEXTS = Set.of("java", "md", "html", "mjs", "js", "py", "json", "properties",
            "yml", "sh", "ps1", "toml");

    /** "sections 6.2 and 25.5", "seção 13": the numbers in group 1. */
    private static final String SECTIONS =
            "(?:[Ss]ections?|[Ss]eção|[Ss]eções) (\\d+(?:\\.\\d+)*(?:(?:, | and | e )\\d+(?:\\.\\d+)*)*)";
    private static final String FILE = "[`'\"(\\[]{0,2}(?:<code>)?MODEL-NOTES\\.md";
    private static final List<Pattern> CITATIONS = List.of(
            Pattern.compile(SECTIONS + " (?:of|in|do|no) (?:the )?" + FILE),
            Pattern.compile(FILE + "(?:</code>)?[`'\")\\]]{0,2}(?:,| \\(|:)? ?" + SECTIONS));

    private static final Pattern LINE_BREAK = Pattern.compile("\\s*\\R\\s*(?:(?:\\*|//|#|>)\\s+)?");

    /** Read once for the tests of the class: the walk of the repository is most of their time. */
    private static Map<Path, String> naming;

    /** A numbered section: its title with the number, the file it is in and its anchor there. */
    record Section(String title, String file, String anchor) {
    }

    @Test
    void everyNumberBelongsToOneSectionAndNoneIsMissing() throws IOException {
        Map<String, Section> sections = sections();
        List<String> top = sections.keySet().stream().filter(number -> !number.contains(".")).toList();
        assertThat(top).as("the sections are numbered 1, 2, 3... across all the files of %s", FOLDER)
                .hasSizeGreaterThanOrEqualTo(40)
                .isEqualTo(Stream.iterate(1, n -> n + 1).limit(top.size()).map(String::valueOf).toList());
        for (String number : top) {
            List<String> under = sections.keySet().stream().filter(other -> other.startsWith(number + ".")).toList();
            for (int i = 0; i < under.size(); i++) {
                assertThat(under.get(i)).as("the subsections of section %s are numbered in order", number)
                        .isEqualTo(number + "." + (i + 1));
                assertThat(sections.get(under.get(i)).file).as("section %s is in the file of section %s", under.get(i), number)
                        .isEqualTo(sections.get(number).file);
            }
        }
        for (Path file : files()) {
            List<String> numbers = headings(file).stream().map(ModelNotesTest::numberOf).filter(n -> !n.isEmpty()).toList();
            assertThat(numbers).as("%s has its sections in the order of their numbers", file.getFileName())
                    .isNotEmpty().isSortedAccordingTo(ModelNotesTest::byNumber);
        }
    }

    @Test
    void theIndexLeadsFromEveryNumberToItsFile() throws IOException {
        List<String> expected = new ArrayList<>();
        for (Map.Entry<String, Section> entry : sections().entrySet()) {
            Section section = entry.getValue();
            String indent = "  ".repeat((int) entry.getKey().chars().filter(c -> c == '.').count());
            expected.add(indent + "- <a name=\"" + section.anchor + "\"></a>[" + section.title + "](" + section.file
                    + "#" + section.anchor + ")");
        }
        List<String> index = read(ROOT.resolve(NOTES)).stream().filter(line -> line.contains("<a name=")).toList();
        assertThat(index).as("the index of %s is that of the files of %s: run \"node scripts/model-notes.mjs\"",
                NOTES, FOLDER).isEqualTo(expected);
        assertThat(headings(ROOT.resolve(NOTES)).stream().filter(title -> !numberOf(title).isEmpty()))
                .as("%s has no numbered section: a section goes in the file of its theme in %s, with the next "
                        + "number, and then into the index (CONTRIBUTING.md, section 2)", NOTES, FOLDER).isEmpty();
    }

    /** The reader who opens a file finds first, in under a page, what it says and what that changes for them. */
    @Test
    void everyFileOpensWithWhatWasFoundAndWhatItChanges() throws IOException {
        String notes = String.join("\n", read(ROOT.resolve(NOTES)));
        Set<String> sections = sections().keySet();
        for (Path file : files()) {
            String name = file.getFileName().toString();
            List<String> titles = headings(file);
            assertThat(notes).as("the table of the themes of %s has %s, under its title", NOTES, name)
                    .contains("| [" + titles.get(0) + "](" + FOLDER + "/" + name + ") | ");
            assertThat(titles.get(1)).as("%s opens with its summary", name).isEqualTo("In short");
            String text = String.join("\n", read(file));
            String summary = text.substring(text.indexOf("\n## In short"), text.indexOf("\n## ", text.indexOf("\n## In short") + 1));
            assertThat(summary).as("the summary of %s", name).containsSubsequence(FOUND, "\n- ", CHANGES, "\n- ");
            assertThat(summary.split("\\s+").length).as("the words of the summary of %s: it is short", name)
                    .isLessThanOrEqualTo(400);
            for (String number : numbersIn(summary, Pattern.compile(SECTIONS))) {
                assertThat(sections).as("the summary of %s names section %s", name, number).contains(number);
            }
        }
    }

    @Test
    void everySectionTheRepositoryCitesExists() throws IOException {
        Set<String> sections = sections().keySet();
        Set<String> missing = new TreeSet<>();
        int citations = 0;
        for (Map.Entry<Path, String> entry : textsThatNameTheNotes().entrySet()) {
            Path file = entry.getKey();
            // a citation can go on in the next line of a comment, of a list or of a paragraph
            String text = LINE_BREAK.matcher(entry.getValue()).replaceAll(" ");
            for (Pattern citation : CITATIONS) {
                for (String number : numbersIn(text, citation)) {
                    citations++;
                    if (!sections.contains(number)) {
                        missing.add(ROOT.relativize(file) + ": section " + number);
                    }
                }
            }
        }
        assertThat(citations).as("citations of a section by its number, found where they are written").isGreaterThan(200);
        assertThat(missing).as("sections cited that are not headings of %s", FOLDER).isEmpty();
    }

    /** The links to an anchor of the notes, in the repository and in the site; those to a release go to its own text. */
    @Test
    void everyLinkToAPlaceInTheNotesFindsIt() throws IOException {
        Map<String, Set<String>> anchors = new TreeMap<>();
        for (Path file : files()) {
            anchors.put(FOLDER + "/" + file.getFileName(), anchors(file));
        }
        Set<String> notes = anchors(ROOT.resolve(NOTES));
        sections().values().forEach(section -> notes.add(section.anchor)); // the entries of the index
        anchors.put(NOTES, notes);
        Pattern link = Pattern.compile("(blob/v[^/]+/)?((?:docs/)?(?:model-notes/[a-z-]+|MODEL-NOTES)\\.md)#([\\p{L}\\p{M}\\p{N}_-]+)");
        int links = 0;
        for (Map.Entry<Path, String> entry : textsThatNameTheNotes().entrySet()) {
            Path file = entry.getKey();
            Matcher found = link.matcher(entry.getValue());
            while (found.find()) {
                if (found.group(1) != null || file.endsWith("scripts/model-notes.mjs")) {
                    continue;
                }
                links++;
                String target = found.group(2).startsWith("model-notes/") ? "docs/" + found.group(2) : found.group(2);
                assertThat(anchors).as("%s links %s", ROOT.relativize(file), found.group()).containsKey(target);
                assertThat(anchors.get(target)).as("%s links %s", ROOT.relativize(file), found.group()).contains(found.group(3));
            }
        }
        assertThat(links).as("links to a place in the notes, those of the index among them").isGreaterThan(sections().size());
    }

    // ------------------------------------------------------------------ the notes

    /** Every numbered section of the files of the themes, in the order of the numbers. */
    static Map<String, Section> sections() throws IOException {
        Map<String, Section> sections = new TreeMap<>(ModelNotesTest::byNumber);
        for (Path file : files()) {
            for (String title : headings(file)) {
                String number = numberOf(title);
                if (!number.isEmpty()) {
                    Section before = sections.put(number, new Section(title, FOLDER + "/" + file.getFileName(), slug(title)));
                    assertThat(before).as("section %s is in %s and in another place", number, file.getFileName()).isNull();
                }
            }
        }
        return sections;
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> files = Files.list(ROOT.resolve(FOLDER))) {
            return files.filter(file -> file.toString().endsWith(".md")).sorted().toList();
        }
    }

    private static List<String> headings(Path file) throws IOException {
        List<String> headings = new ArrayList<>();
        boolean fence = false;
        for (String line : read(file)) {
            if (FENCE.matcher(line).lookingAt()) {
                fence = !fence;
            } else if (!fence) {
                Matcher heading = HEADING.matcher(line);
                if (heading.matches()) {
                    headings.add(heading.group(1));
                }
            }
        }
        return headings;
    }

    private static Set<String> anchors(Path file) throws IOException {
        Set<String> anchors = new HashSet<>();
        for (String title : headings(file)) {
            assertThat(anchors.add(slug(title))).as("%s has two headings \"%s\"", file.getFileName(), title).isTrue();
        }
        return anchors;
    }

    private static String numberOf(String title) {
        Matcher number = NUMBERED.matcher(title);
        return number.matches() ? number.group(1) : "";
    }

    private static int byNumber(String a, String b) {
        int[] x = Arrays.stream(a.split("\\.")).mapToInt(Integer::parseInt).toArray();
        int[] y = Arrays.stream(b.split("\\.")).mapToInt(Integer::parseInt).toArray();
        return Arrays.compare(x, y);
    }

    /** The anchor GitHub gives a heading, as in scripts/model-notes.mjs. */
    private static String slug(String title) {
        return title.replaceAll("`([^`]*)`", "$1").replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
                .replaceAll("\\*\\*([^*]+)\\*\\*", "$1").replaceAll("\\*([^*]+)\\*", "$1").toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}\\p{Pc}\\- ]", "").replace(' ', '-');
    }

    private static List<String> numbersIn(String text, Pattern citation) {
        List<String> numbers = new ArrayList<>();
        Matcher cited = citation.matcher(text);
        while (cited.find()) {
            Matcher number = NUMBER.matcher(cited.group(1));
            while (number.find()) {
                numbers.add(number.group());
            }
        }
        return numbers;
    }

    private static List<String> read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).lines().toList();
    }

    /** The texts of the repository that name the notes, without what is built, fetched or measured. */
    private static synchronized Map<Path, String> textsThatNameTheNotes() throws IOException {
        if (naming != null) {
            return naming;
        }
        Map<Path, String> texts = new TreeMap<>();
        Files.walkFileTree(ROOT, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path folder, BasicFileAttributes attributes) {
                return !folder.equals(ROOT) && SKIPPED.contains(folder.getFileName().toString())
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                String name = file.getFileName().toString();
                if (TEXTS.contains(name.substring(name.lastIndexOf('.') + 1)) && attributes.size() < 2_000_000) {
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    if (text.contains(NOTES) || text.contains("model-notes/")) {
                        texts.put(file, text);
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
        naming = texts;
        return naming;
    }
}
