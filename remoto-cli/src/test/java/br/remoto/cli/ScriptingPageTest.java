package br.remoto.cli;

import br.remoto.core.protocol.Measure;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;
import picocli.CommandLine.Model.OptionSpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page of the guide on running ReMoto outside the browser ({@code docs/guide/scripting/}, and
 * {@code docs/guide/pt/scripting/} in Portuguese) against the programs it describes.
 *
 * <p>The summary that came before it, a paragraph of the quick guide, described {@code converge} as
 * a command that "runs extra seeds until mean/CV settle within a tolerance" for months after the
 * command had become a study of the integration step: nothing compared the text with the command.
 * This test does, in the direction in which a page goes stale: what the programs have and the page
 * does not mention. Every subcommand of {@code remoto} has a section or an item of its own with its
 * name as the id, and every option of the subcommand is named in it; every function of
 * {@code --measure} is named in the section of {@code sweep}; every public name of {@code pyremoto}
 * that a script calls, and every subcommand of {@code python -m pyremoto}, is named in the section on
 * Python or on the formats. Both languages, with the same sections.
 *
 * <p>It does not check that what the page says about each one is right; that is still read by a
 * person. It checks that nothing was added to the programs without the page hearing of it.
 */
class ScriptingPageTest {

    private static final Path DOCS = Path.of("..", "docs", "guide");
    private static final Path PYTHON = Path.of("..", "python", "src", "pyremoto");
    private static final List<Path> PAGES = List.of(
            DOCS.resolve(Path.of("scripting", "index.html")),
            DOCS.resolve(Path.of("pt", "scripting", "index.html")));

    /** Names of {@code pyremoto.__all__} a script receives but does not call or build by name. */
    private static final Set<String> RETURNED_TYPES = Set.of(
            "__version__", "Output", "Neuron", "SpikeOutput", "Series", "Signals", "Table");

    @Test
    void everySubcommandAndEachOfItsOptionsIsInItsOwnPlace() throws IOException {
        Map<String, CommandLine> subcommands = new CommandLine(new RemotoCli()).getSubcommands();
        assertThat(subcommands).as("the subcommands of remoto").containsKeys("run", "sweep", "converge");
        for (Path page : PAGES) {
            String html = read(page);
            for (Map.Entry<String, CommandLine> sub : subcommands.entrySet()) {
                String name = sub.getKey();
                String place = text(element(html, name, page));
                assertThat(place).as("%s: the place of remoto %s names the command", page, name)
                        .containsPattern(word("remoto " + name));
                for (OptionSpec option : sub.getValue().getCommandSpec().options()) {
                    if (option.usageHelp() || option.versionHelp()) {
                        continue;
                    }
                    boolean named = Arrays.stream(option.names()).anyMatch(n -> Pattern.compile(word(n)).matcher(place).find());
                    assertThat(named).as("%s: remoto %s %s is named in #%s", page, name,
                            String.join(", ", option.names()), name).isTrue();
                }
            }
        }
    }

    @Test
    void everyFunctionOfMeasureIsInTheSectionOfSweep() throws IOException {
        for (Path page : PAGES) {
            String sweep = text(element(read(page), "sweep", page));
            for (Measure.Function f : Measure.Function.values()) {
                assertThat(sweep).as("%s: the function %s of --measure", page, f.text()).containsPattern(word(f.text()));
            }
        }
    }

    @Test
    void whatAScriptCallsInPyremotoIsOnThePage() throws IOException {
        String init = Files.readString(PYTHON.resolve("__init__.py"), StandardCharsets.UTF_8);
        Matcher all = Pattern.compile("(?s)__all__\\s*=\\s*\\[(.*?)]").matcher(init);
        assertThat(all.find()).as("__all__ in pyremoto/__init__.py").isTrue();
        List<String> names = new ArrayList<>();
        Matcher quoted = Pattern.compile("\"([^\"]+)\"").matcher(all.group(1));
        while (quoted.find()) {
            if (!RETURNED_TYPES.contains(quoted.group(1))) {
                names.add(quoted.group(1));
            }
        }
        assertThat(names).as("the public names of pyremoto").contains("Run", "Scenario", "run_local", "Client");

        String main = Files.readString(PYTHON.resolve("__main__.py"), StandardCharsets.UTF_8);
        List<String> commands = new ArrayList<>();
        Matcher parser = Pattern.compile("add_parser\\(\\s*\"([^\"]+)\"").matcher(main);
        while (parser.find()) {
            commands.add(parser.group(1));
        }
        assertThat(commands).as("the subcommands of python -m pyremoto").contains("info", "nwb");

        for (Path page : PAGES) {
            String html = read(page);
            String python = text(element(html, "python", page)) + "\n" + text(element(html, "api", page)) + "\n"
                    + text(element(html, "formats", page));
            for (String name : names) {
                assertThat(python).as("%s: pyremoto.%s", page, name).containsPattern(word(name));
            }
            for (String command : commands) {
                assertThat(python).as("%s: python -m pyremoto %s", page, command)
                        .containsPattern(word("pyremoto " + command));
            }
        }
    }

    /** The table of the names of the outputs is that of pyremoto (issue #199), name by name and in its order. */
    @Test
    void theEnglishNamesOfTheOutputsAreThoseOfPyremoto() throws IOException {
        List<String> names = rows(read(PYTHON.resolve("output_names.json")).replaceFirst("(?s).*\"outputs\"", ""),
                "\"english\": \"([^\"]+)\", \"file\": \"([^\"]+)\"");
        assertThat(names).as("the outputs of output_names.json").hasSizeGreaterThan(40);
        for (Path page : PAGES) {
            Matcher table = Pattern.compile("(?s)<table id=\"output-names\">.*?</table>").matcher(read(page));
            assertThat(table.find()).as("%s: the table of the names of the outputs", page).isTrue();
            assertThat(rows(table.group().replace("&lt;", "<").replace("&gt;", ">"),
                    "<th scope=\"row\"><code>(.+?)</code></th>\\s*<td><code>(.+?)</code></td>"))
                    .as("%s: the English name and that of the file", page).isEqualTo(names);
        }
    }

    private static List<String> rows(String text, String pattern) {
        return Pattern.compile(pattern).matcher(text).results().map(m -> m.group(1) + " = " + m.group(2)).toList();
    }

    @Test
    void bothLanguagesHaveTheSameSections() throws IOException {
        List<List<String>> ids = new ArrayList<>();
        for (Path page : PAGES) {
            List<String> found = new ArrayList<>();
            Matcher id = Pattern.compile("<(?:section|li)\\b[^>]*\\bid=\"([^\"]+)\"").matcher(read(page));
            while (id.find()) {
                found.add(id.group(1));
            }
            ids.add(found);
        }
        assertThat(ids.get(1)).as("the sections and items of the Portuguese page, in order").isEqualTo(ids.get(0));
    }

    /**
     * The section or the list item with this id: from its opening tag to its own closing one. Neither
     * nests in itself on the page, so the first closing tag after the opening one is its own.
     */
    private static String element(String html, String id, Path page) {
        Matcher open = Pattern.compile("<(section|li)\\b[^>]*\\bid=\"" + Pattern.quote(id) + "\"[^>]*>").matcher(html);
        assertThat(open.find()).as("%s: a section or an item with id=\"%s\"", page, id).isTrue();
        int end = html.indexOf("</" + open.group(1) + ">", open.end());
        assertThat(end).as("%s: the end of #%s", page, id).isPositive();
        return html.substring(open.start(), end);
    }

    /** The text of a piece of the page: no tags, the entities the page uses read back. */
    private static String text(String html) {
        return html.replaceAll("<[^>]+>", "")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&")
                .replaceAll("\\s+", " ");
    }

    /** The text as a whole word: {@code --seed} does not match inside {@code --seeds}. */
    private static String word(String s) {
        return "(?<![\\w-])" + Pattern.quote(s) + "(?![\\w-])";
    }

    private static String read(Path page) throws IOException {
        return Files.readString(page, StandardCharsets.UTF_8);
    }
}
