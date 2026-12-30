package br.remoto.web;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The validity matrix of MODEL-NOTES.md in the shape the page of the site is built from (issue
 * #175): {@code scripts/validity-page.mjs} reads the section "The validity matrix" at each release
 * and writes docs/guide/validity/ and docs/guide/pt/validity/. A row out of this shape would stop
 * the release, so it stops here, at the commit that writes it.
 *
 * <p>The shape: a table of eight columns under the names the script knows; in every row, a measure,
 * code marks that close, a status that names one of the five at the start of a clause, an origin that
 * is made of the three, and a record that says where the numbers are (a section of the model notes that
 * exists, an issue, a test class that exists, a file). The origin says what the data of the row had
 * already served for, and it has to agree with the class of its sources in the inventory of section 42.1.
 * The opening of the section is the part of the page that is translated: each
 * paragraph and each item of it has its Portuguese in {@code scripts/validity-page-pt.json}, and so
 * has each column, each status and each origin. After the table comes the list of the works the rows cite, each in
 * full: a work cited is in the list, and a work of the list is cited.
 *
 * <p>The rules are those of the script, said again in Java so that {@code ./mvnw test} sees them
 * without Node; the CI also runs the script itself ({@code node scripts/validity-page.mjs --check}),
 * which is what the release runs.
 */
class ValidityMatrixTest {

    private static final Path ROOT = Path.of("..");
    private static final String NOTES = "MODEL-NOTES.md";
    private static final String TITLE = "## The validity matrix";
    private static final String REFERENCES = "### References of the matrix";
    private static final List<String> COLUMNS = List.of("Measure", "Scenario", "Reference (licence)",
            "Result: ReMoto against the reference", "Condition", "Status", "Origin", "Record");
    private static final List<String> STATUSES =
            List.of("reproduces", "does not reproduce", "open", "absent", "not checked");
    private static final String CHOSEN = "chosen";
    private static final String ALREADY_USED = "source already used";
    private static final String ONLY_COMPARED = "only compared";
    private static final List<String> ORIGINS = List.of(CHOSEN, ALREADY_USED, ONLY_COMPARED);
    /** What a row with no comparison has in the place of a reference and of an origin. */
    private static final String NONE = "—";
    private static final Path INVENTORY = ROOT.resolve("docs/model-notes/calibration-and-person.md");
    private static final int MEASURE = 0;
    private static final int REFERENCE = 2;
    private static final int STATUS = 5;
    private static final int ORIGIN = 6;
    private static final int RECORD = 7;

    private static final Pattern SECTIONS =
            Pattern.compile("\\bsections? (\\d+(?:\\.\\d+)*(?:(?:, | and )\\d+(?:\\.\\d+)*)*)");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)*");
    /** A name and a year, as the rows cite a work: "Tracy (2007)", "Farina et al., 2008". */
    private static final Pattern CITATION =
            Pattern.compile("\\p{Lu}[\\p{L}'’-]+(?: et al\\.)?(?:, | \\()(?:19|20)\\d\\d(?![\\d-])");
    private static final Pattern ET_AL = Pattern.compile("\\p{Lu}[\\p{L}'’-]+ et al\\b");
    /** A source of a reference: a deposit of OSF, the first name before a year, "Krenn, Gordineer and Stokic (2026)", or an "et al." with none. */
    private static final Pattern SOURCE = Pattern.compile("(OSF \\w+)|(\\p{Lu}[\\p{L}'’-]+)(?:, \\p{Lu}[\\p{L}'’-]+)*"
            + "(?:,? and (?:\\p{Ll}+ )?\\p{Lu}[\\p{L}'’-]+| et al\\.)?,? \\(((?:19|20)\\d\\d)"
            + "|(\\p{Lu}[\\p{L}'’-]+) et al\\.");
    private static final Pattern DEFINITION = Pattern.compile("^\\*\\*([^*]+)\\*\\*: .*");

    @Test
    void theTableHasTheEightColumnsThePageIsBuiltFrom() throws IOException {
        Matrix matrix = Matrix.read();
        assertThat(cells(matrix.table.get(0))).as("the header of the matrix").isEqualTo(COLUMNS);
        assertThat(matrix.table.get(1).trim()).as("the rule under the header").matches("\\|(\\s*:?-+:?\\s*\\|)+");
        assertThat(matrix.rows).as("the rows of the matrix").isNotEmpty();
        for (Row row : matrix.rows) {
            assertThat(row.cells).as("%s has the eight columns: %s", row.where, row.cells.get(0)).hasSize(COLUMNS.size());
            assertThat(row.cells.get(MEASURE)).as("%s has a measure", row.where).isNotBlank();
            for (int c = 0; c < COLUMNS.size(); c++) {
                assertThat(row.cells.get(c).chars().filter(ch -> ch == '`').count() % 2)
                        .as("%s, column %s: a code mark is not closed", row.where, COLUMNS.get(c)).isZero();
            }
        }
    }

    @Test
    void theStatusOfEveryRowNamesOneOfTheFive() throws IOException {
        for (Row row : Matrix.read().rows) {
            assertThat(statusesOf(row.cells.get(STATUS)))
                    .as("%s (%s): the status starts, or a clause of it after ; or : starts, with one of %s",
                            row.where, row.cells.get(MEASURE), STATUSES)
                    .isNotEmpty();
        }
    }

    /** The rule itself: where one of the five words is a status and where it is a word of the sentence. */
    @Test
    void aStatusIsNamedAtTheStartOfAClause() {
        assertThat(statusesOf("reproduces")).containsExactly("reproduces");
        assertThat(statusesOf("reproduces (10 and 30% MVC); does not reproduce (50%)"))
                .containsExactly("reproduces", "does not reproduce");
        assertThat(statusesOf("does not reproduce as published; reproduces with the option"))
                .containsExactly("does not reproduce", "reproduces");
        assertThat(statusesOf("share of the TA: reproduces")).containsExactly("reproduces");
        assertThat(statusesOf("open: the noise of the grids was not compared")).containsExactly("open");
        assertThat(statusesOf("absent (as published); does not reproduce (stored depression)"))
                .containsExactly("absent", "does not reproduce");
        assertThat(statusesOf("not checked")).containsExactly("not checked");
        assertThat(statusesOf("open data exist for it")).as("a word of the sentence, not a status").isEmpty();
        assertThat(statusesOf("the model reproduces it")).as("not at the start of a clause").isEmpty();
        assertThat(statusesOf("unknown (it reproduces; open)")).as("inside parentheses is not a clause").isEmpty();
        assertThat(statusesOf("`open`: reproduces")).as("code is not read").containsExactly("reproduces");
    }

    @Test
    void everyRowWithAComparisonHasItsOrigin() throws IOException {
        for (Row row : Matrix.read().rows) {
            String origin = row.cells.get(ORIGIN);
            boolean compared = !row.cells.get(REFERENCE).equals(NONE)
                    && !statusesOf(row.cells.get(STATUS)).equals(List.of("not checked"));
            if (compared) {
                assertThat(originsOf(origin))
                        .as("%s (%s): the origin is one or more of %s, each once, after ; and with what it is of in "
                                + "parentheses, and it is \"%s\"", row.where, row.cells.get(MEASURE), ORIGINS, origin)
                        .isNotEmpty();
            } else {
                assertThat(origin).as("%s (%s) has no comparison, so it has no origin", row.where, row.cells.get(MEASURE))
                        .isEqualTo(NONE);
            }
        }
    }

    /** The rule itself: the cell is made of the three origins and of what each is of, and of nothing else. */
    @Test
    void anOriginIsTheWholeClause() {
        assertThat(originsOf("only compared")).containsExactly(ONLY_COMPARED);
        assertThat(originsOf("chosen (A22, by its `gKQ`); source already used (A12)"))
                .containsExactly(CHOSEN, ALREADY_USED);
        assertThat(originsOf("chosen (the rate; the coherence)")).as("a ; inside parentheses").containsExactly(CHOSEN);
        assertThat(originsOf("chosen by the authors")).as("more than the origin outside parentheses").isEmpty();
        assertThat(originsOf("chosen (the rate); chosen (the force)")).as("one origin twice").isEmpty();
        assertThat(originsOf("compared")).as("not one of the three").isEmpty();
        assertThat(originsOf("")).isEmpty();
    }

    /**
     * The origin of a row and the class of its sources in section 42.1 say one thing in two places. A row
     * "only compared" of a source that chose a value would pass a fit off as a prediction, and a value
     * chosen with a source that the inventory has as "compared" would leave it open to the gate (section 42).
     */
    @Test
    void theOriginAgreesWithTheClassOfTheSourcesOfTheRow() throws IOException {
        Map<String, Set<String>> inventory = inventory();
        List<String> unnamed = new ArrayList<>();
        String before = "";
        for (Row row : Matrix.read().rows) {
            String reference = row.cells.get(REFERENCE);
            if (reference.equals("as above")) {
                reference = before;
            }
            before = reference;
            List<String> origins = originsOf(row.cells.get(ORIGIN));
            if (origins.isEmpty()) {
                continue;
            }
            Set<String> classes = new TreeSet<>();
            Matcher source = SOURCE.matcher(reference);
            while (source.find()) {
                String name = Stream.of(1, 2, 4).map(source::group).filter(Objects::nonNull).findFirst().orElseThrow();
                String year = source.group(3) == null ? "" : source.group(3);
                Pattern named = Pattern.compile("(?<![\\p{L}])" + Pattern.quote(name) + "(?![\\p{L}])[^;]*" + year);
                Set<String> found = new TreeSet<>();
                inventory.forEach((sources, its) -> {
                    if (named.matcher(sources).find()) {
                        found.addAll(its);
                    }
                });
                assertThat(found).as("%s: %s %s is in the inventory of section 42.1", row.where, name, year).isNotEmpty();
                if (found.size() > 1) {
                    // two sources can have one name and year, and the other one may still be never used
                    found.remove("never used");
                }
                classes.addAll(found);
            }
            if (classes.isEmpty()) {
                unnamed.add(reference);
                continue;
            }
            String what = row.where + " (" + row.cells.get(MEASURE) + "), whose sources are " + classes + " in section 42.1";
            assertThat(classes).as(what).isSubsetOf("tuned", "compared");
            if (origins.contains(ONLY_COMPARED)) {
                assertThat(classes).as("%s: \"%s\" is for a source \"compared\"", what, ONLY_COMPARED).contains("compared");
            }
            assertThat(origins.contains(CHOSEN) || origins.contains(ALREADY_USED))
                    .as("%s: \"%s\" or \"%s\" is for a source \"tuned\", and a source \"tuned\" is one of the two", what, CHOSEN, ALREADY_USED)
                    .isEqualTo(classes.contains("tuned"));
        }
        assertThat(unnamed).as("the rows whose reference names no source")
                .containsExactly("the references of the rows of each clone");
    }

    /** The page links every "section N" it reads, in any column and in the opening, to that heading. */
    @Test
    void theSectionsTheMatrixNamesAreHeadingsOfTheNotes() throws IOException {
        Matrix matrix = Matrix.read();
        List<String> texts = new ArrayList<>(matrix.opening);
        for (Row row : matrix.rows) {
            texts.addAll(row.cells);
        }
        Set<String> named = new HashSet<>();
        for (String text : texts) {
            Matcher sections = SECTIONS.matcher(text.replaceAll("`[^`]*`", "x"));
            while (sections.find()) {
                Matcher number = NUMBER.matcher(sections.group(1));
                while (number.find()) {
                    named.add(number.group());
                }
            }
        }
        assertThat(named).as("the matrix names sections").isNotEmpty();
        assertThat(ModelNotesTest.sections().keySet())
                .as("every section the matrix names is a numbered heading of a file of docs/model-notes/")
                .containsAll(named);
    }

    @Test
    void everyWorkTheRowsCiteIsInFullInTheReferences() throws IOException {
        Matrix matrix = Matrix.read();
        List<Reference> references = matrix.references;
        assertThat(references).as("the works under \"%s\"", REFERENCES).isNotEmpty();
        assertThat(references.stream().map(Reference::name)).as("each work is in the list once").doesNotHaveDuplicates();
        for (Reference reference : references) {
            assertThat(reference.full).as("%s: the authors, the year, the title and a link to the work", reference.name)
                    .matches(".+ \\((19|20)\\d\\d\\)\\. .+\\]\\([a-z]+:.+\\).*");
        }
        // a work is cited by its name and by what the rows call it; the longest first: "Crouzier et al. (2018)"
        // before the "Crouzier et al." it starts with
        List<String> longestFirst = references.stream().flatMap(r -> Stream.of(r.name, r.called)).distinct()
                .sorted(Comparator.comparingInt(String::length).reversed()).toList();
        Set<String> cited = new HashSet<>();
        for (Row row : matrix.rows) {
            String text = String.join(" | ", row.cells).replaceAll("`[^`]*`", "x");
            for (String words : longestFirst) {
                String without = Reference.citation(words).matcher(text).replaceAll("x");
                if (!without.equals(text)) {
                    // more than one work may be under the same words ("others, section 32")
                    references.stream().filter(r -> words.equals(r.name) || words.equals(r.called)).forEach(r -> cited.add(r.name));
                }
                text = without;
            }
            // a name and a year, or an "et al." of no work of the list
            assertThat(Stream.concat(CITATION.matcher(text).results().map(MatchResult::group),
                    ET_AL.matcher(text).results().map(MatchResult::group)
                            .filter(name -> references.stream().noneMatch(r -> r.name.contains(name)))).toList())
                    .as("%s cites a work that is not under \"%s\" of %s", row.where, REFERENCES, NOTES).isEmpty();
        }
        assertThat(references.stream().map(Reference::name)).as("no row cites it: it leaves the list").allMatch(cited::contains);
    }

    @Test
    void theRecordOfEveryRowSaysWhereItIs() throws IOException {
        Set<String> tests = testClasses();
        Pattern test = Pattern.compile("`([A-Z][A-Za-z0-9]*Test)`");
        for (Row row : Matrix.read().rows) {
            String record = row.cells.get(RECORD);
            boolean names = Pattern.compile("\\bsections? \\d").matcher(record).find()
                    || Pattern.compile("\\bissues? #\\d").matcher(record).find()
                    || Pattern.compile("`[^`]+`").matcher(record).find();
            assertThat(names)
                    .as("%s (%s): the record names a section of the model notes, an issue, a test or a file, "
                            + "and it is \"%s\"", row.where, row.cells.get(MEASURE), record)
                    .isTrue();
            Matcher named = test.matcher(record);
            while (named.find()) {
                assertThat(tests).as("%s: the test its record names", row.where).contains(named.group(1));
            }
        }
    }

    /**
     * The opening is translated by hand, paragraph by paragraph, under its English as the key. A
     * paragraph changed in MODEL-NOTES.md is a key that no longer matches, and the release would stop
     * at it; a key left behind is Portuguese nobody reads any more.
     */
    @Test
    void theOpeningTheColumnsTheStatusesAndTheOriginsHaveTheirPortuguese() throws IOException {
        JsonNode pt = JsonMapper.builder().build().readTree(
                Files.readString(ROOT.resolve("scripts/validity-page-pt.json"), StandardCharsets.UTF_8));
        Matrix matrix = Matrix.read();
        assertThat(matrix.opening).as("the opening of the matrix").isNotEmpty();
        assertThat(pt.get("opening").propertyNames())
                .as("the keys of \"opening\" in scripts/validity-page-pt.json are the paragraphs and the items "
                        + "of the section, each with its line breaks made into spaces")
                .containsExactlyInAnyOrderElementsOf(matrix.opening);
        for (String english : matrix.opening) {
            String portuguese = pt.get("opening").get(english).asString();
            assertThat(portuguese).as("the Portuguese of: %s", english).isNotBlank();
            Matcher definition = DEFINITION.matcher(english);
            if (definition.matches() && (STATUSES.contains(definition.group(1)) || ORIGINS.contains(definition.group(1)))) {
                assertThat(portuguese).as("the item that defines a status or an origin keeps its English key, which the "
                        + "page turns into its mark").startsWith("**" + definition.group(1) + "**: ");
            }
        }
        assertThat(pt.get("columns").propertyNames()).as("the columns in Portuguese")
                .containsExactlyInAnyOrderElementsOf(COLUMNS);
        assertThat(pt.get("statuses").propertyNames()).as("the statuses in Portuguese")
                .containsExactlyInAnyOrderElementsOf(STATUSES);
        assertThat(pt.get("origins").propertyNames()).as("the origins in Portuguese")
                .containsExactlyInAnyOrderElementsOf(ORIGINS);
        for (String word : Stream.concat(STATUSES.stream(), ORIGINS.stream()).toList()) {
            assertThat(matrix.opening).as("the opening defines \"%s\"", word).anyMatch(text -> text.startsWith("**" + word + "**: "));
        }
    }

    // ------------------------------------------------------------------ the rules of the script

    /** The statuses a cell names: one of the five at the start of the cell or of a clause of it. */
    static List<String> statusesOf(String cell) {
        String text = cell.replaceAll("`[^`]*`", "x");
        List<String> found = new ArrayList<>();
        int depth = 0;
        boolean start = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (start) {
                if (c == ' ') {
                    continue;
                }
                String rest = text.substring(i);
                for (String status : STATUSES) {
                    if (rest.startsWith(status) && named(status, rest.substring(status.length()))) {
                        if (!found.contains(status)) {
                            found.add(status);
                        }
                        break;
                    }
                }
                start = false;
            }
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (depth == 0 && (c == ';' || c == ':')) {
                start = true;
            }
        }
        return found;
    }

    /** The origins a cell is made of, or none when it holds anything else outside parentheses. */
    static List<String> originsOf(String cell) {
        String text = cell.replaceAll("`[^`]*`", "x");
        for (String without = ""; !without.equals(text); ) {
            without = text;
            text = text.replaceAll(" ?\\([^()]*\\)", "");
        }
        List<String> names = Stream.of(text.split(";", -1)).map(String::trim).toList();
        return ORIGINS.containsAll(names) && new HashSet<>(names).size() == names.size() ? names : List.of();
    }

    /** The inventory of section 42.1: the sources of each row, and its class (two rows may name one source). */
    private static Map<String, Set<String>> inventory() throws IOException {
        Map<String, Set<String>> classes = new HashMap<>();
        boolean inside = false;
        for (String line : Files.readString(INVENTORY, StandardCharsets.UTF_8).lines().toList()) {
            if (line.startsWith("#")) {
                inside = line.startsWith("### 42.1 ");
            } else if (inside && line.startsWith("|") && !line.startsWith("|---")) {
                List<String> cells = cells(line);
                classes.computeIfAbsent(cells.get(0), sources -> new TreeSet<>()).add(cells.get(cells.size() - 1));
            }
        }
        assertThat(classes).as("the inventory of section 42.1").hasSizeGreaterThan(60);
        return classes;
    }

    /** "open" and "absent" are words of a sentence too, so they count only when they end the clause. */
    private static boolean named(String status, String after) {
        if (status.equals("open") || status.equals("absent")) {
            return after.isEmpty() || ":;,".indexOf(after.charAt(0)) >= 0 || after.startsWith(" (");
        }
        return after.isEmpty() || !Character.isLetter(after.charAt(0));
    }

    private static List<String> cells(String line) {
        String text = line.trim();
        assertThat(text).as("a line of the table starts and ends with |").startsWith("|").endsWith("|");
        List<String> cells = new ArrayList<>();
        for (String cell : text.substring(1, text.length() - 1).split("\\|", -1)) {
            cells.add(cell.trim());
        }
        return cells;
    }

    private static Set<String> testClasses() throws IOException {
        Set<String> names = new HashSet<>();
        try (Stream<Path> modules = Files.list(ROOT)) {
            for (Path module : modules.toList()) {
                Path tests = module.resolve("src/test/java");
                if (!Files.isDirectory(tests)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(tests)) {
                    files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".java"))
                            .forEach(name -> names.add(name.substring(0, name.length() - ".java".length())));
                }
            }
        }
        return names;
    }

    private record Row(String where, List<String> cells) {
    }

    /** A work of the list: its name, what the rows call it (the name, most times) and the reference in full. */
    private record Reference(String name, String called, String full) {

        private static final Pattern ITEM = Pattern.compile("^\\*\\*([^*]+)\\*\\*(?: \\((.+?)\\))?: (.+)$");
        private static final Pattern NAME_AND_YEAR = Pattern.compile("^(.+) \\((\\d{4}[a-z]?(?:, [A-Z]+)?)\\)$");

        static Reference of(String item) {
            Matcher parts = ITEM.matcher(item);
            assertThat(parts.matches()).as("a reference is \"- **Author (year)**: ...\": %s", item).isTrue();
            return new Reference(parts.group(1), parts.group(2) == null ? parts.group(1) : parts.group(2), parts.group(3));
        }

        /** "Blum et al. (2017)" is cited as "Blum et al. (2017" and as "Blum et al., 2017"; the others as they are written. */
        static Pattern citation(String words) {
            Matcher parts = NAME_AND_YEAR.matcher(words);
            return Pattern.compile(parts.matches()
                    ? Pattern.quote(parts.group(1)) + "(?: \\(|, )" + Pattern.quote(parts.group(2)) + "(?![a-z0-9])"
                    : Pattern.quote(words));
        }
    }

    /** The section of the matrix: its opening by paragraph and item, its table and the works it cites. */
    private record Matrix(List<String> opening, List<String> table, List<Row> rows, List<Reference> references) {

        static Matrix read() throws IOException {
            List<String> notes = Files.readString(ROOT.resolve(NOTES), StandardCharsets.UTF_8).lines().toList();
            int first = notes.indexOf(TITLE);
            assertThat(first).as("%s has the section \"%s\"", NOTES, TITLE).isNotNegative();
            int last = first + 1;
            while (last < notes.size() && !notes.get(last).startsWith("## ")) {
                last++;
            }
            List<String> section = notes.subList(first + 1, last);
            int tableAt = 0;
            while (tableAt < section.size() && !section.get(tableAt).startsWith("|")) {
                tableAt++;
            }
            assertThat(tableAt).as("the section of the matrix has a table").isLessThan(section.size());
            int tableEnd = tableAt;
            while (tableEnd < section.size() && section.get(tableEnd).startsWith("|")) {
                tableEnd++;
            }
            List<String> table = section.subList(tableAt, tableEnd);
            assertThat(table.size()).as("the table has a header, a rule and rows").isGreaterThan(2);
            List<Row> rows = new ArrayList<>();
            for (int i = 2; i < table.size(); i++) {
                rows.add(new Row("row " + (i - 1) + " of the matrix", cells(table.get(i))));
            }
            List<String> opening = blocks(section.subList(0, tableAt));
            int referencesAt = section.indexOf(REFERENCES);
            assertThat(referencesAt).as("the section of the matrix has \"%s\" after its table", REFERENCES)
                    .isGreaterThanOrEqualTo(tableEnd);
            opening.addAll(blocks(section.subList(tableEnd, referencesAt)));
            // the paragraph before the list is for who edits it, and the page has its own
            List<Reference> references = blocks(section.subList(referencesAt + 1, section.size())).stream()
                    .filter(block -> block.startsWith("**")).map(Reference::of).toList();
            return new Matrix(opening, table, rows, references);
        }

        /** The paragraphs and the items of the lists of a stretch of Markdown, line breaks made into spaces. */
        private static List<String> blocks(List<String> lines) {
            List<String> out = new ArrayList<>();
            StringBuilder open = null;
            boolean item = false;
            for (String raw : lines) {
                String line = raw.stripTrailing();
                if (line.isBlank()) {
                    open = null;
                    item = false;
                } else if (line.startsWith("- ")) {
                    open = new StringBuilder(line.substring(2).trim());
                    out.add("");
                    item = true;
                } else if (item && line.matches("^\\s+\\S.*")) {
                    open.append(' ').append(line.trim());
                } else if (open != null && !item) {
                    open.append(' ').append(line.trim());
                } else {
                    open = new StringBuilder(line.trim());
                    out.add("");
                    item = false;
                }
                if (open != null) {
                    out.set(out.size() - 1, open.toString());
                }
            }
            return out;
        }
    }
}
