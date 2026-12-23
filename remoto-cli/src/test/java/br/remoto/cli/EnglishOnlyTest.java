package br.remoto.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import picocli.CommandLine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The command line speaks English (issue #181): it used to speak Portuguese, which left out the
 * readers outside Brazil that the manual, in English, sends to it. This keeps the next option or
 * error from coming back in Portuguese.
 *
 * <p>What stays in Portuguese is data, not text: the names of the outputs ({@code disparos-SOL},
 * {@code forca-SOL}, {@code emg-bruto-SOL}) and the default folders ({@code ./resultados},
 * {@code ./varredura}), which scripts already read.
 */
class EnglishOnlyTest {

    private static final Pattern NAMES = Pattern.compile("\\./(resultados|varredura)|(disparos|forca|emg-bruto)-\\w+");

    /** Accents that English does not have, and common words of Portuguese that English does not have either. */
    private static final Pattern PORTUGUESE = Pattern.compile("[ãõçáàâéêíóôúÃÕÇÁÀÂÉÊÍÓÔÚ]"
            + "|(?<![\\w-])(erro|aviso|arquivo|arquivos|coluna|colunas|linha|linhas|tabela|valor|valores|janela|passo"
            + "|semente|sementes|medida|medidas|disparo|disparos|nervo|trato|limiar|pasta|deve|precisa|nenhum|nenhuma"
            + "|para|com|sem|uma|dos|das|pelo|pela|cada|entre|quando|ausente|maior|menor|tempo|desligado)(?![\\w-])");

    /** Files whose texts the command line never shows, or whose Portuguese is a stored value. */
    private static final Set<String> NOT_SHOWN = Set.of(
            // the description written in the scenario that export-legacy makes
            "LegacyDatabase.java",
            // only the site gives these
            "Ids.java", "UserId.java", "StaleWriteException.java", "FileScenarioRepository.java", "ResultFiles.java");

    @Test
    void theHelpOfEveryCommandIsInEnglish() {
        Map<String, String> help = new TreeMap<>();
        collect(new CommandLine(new RemotoCli()), help);

        assertThat(help).as("the commands found").containsKeys("remoto", "remoto run", "remoto sweep", "remoto converge",
                "remoto validate", "remoto emg-noise", "remoto export-legacy", "remoto threshold-tracking");
        help.forEach((command, text) -> assertThat(portuguese(text)).as("--help of " + command).isEmpty());
    }

    private static void collect(CommandLine command, Map<String, String> help) {
        help.put(command.getCommandSpec().qualifiedName(), command.getUsageMessage());
        command.getSubcommands().values().forEach(sub -> collect(sub, help));
    }

    /** The errors and warnings too: every text written in the code, in the modules the command line runs. */
    @ParameterizedTest
    @ValueSource(strings = {"remoto-cli", "remoto-core", "remoto-storage"})
    void theTextsOfTheCodeAreInEnglish(String module) throws IOException {
        Path sources = Path.of("..", module, "src", "main", "java");
        List<String> found = new ArrayList<>();
        int texts = 0;
        try (var files = Files.walk(sources)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                if (NOT_SHOWN.contains(file.getFileName().toString())) {
                    continue;
                }
                for (String text : texts(Files.readString(file))) {
                    texts++;
                    // a name with neither a space nor an accent is data: a column, a table, an output
                    if ((text.contains(" ") || !text.chars().allMatch(c -> c < 128)) && !portuguese(text).isEmpty()) {
                        found.add(file.getFileName() + ": " + text);
                    }
                }
            }
        }
        assertThat(texts).as("texts read in " + sources).isGreaterThan(50);
        assertThat(found).isEmpty();
    }

    private static List<String> portuguese(String text) {
        List<String> found = new ArrayList<>();
        Matcher m = PORTUGUESE.matcher(NAMES.matcher(text).replaceAll(""));
        while (m.find()) {
            found.add(m.group());
        }
        return found;
    }

    /** The string literals of a source, without those in comments. */
    private static List<String> texts(String source) {
        List<String> texts = new ArrayList<>();
        Matcher m = Pattern.compile("/\\*[\\s\\S]*?\\*/|//[^\\n]*|'(?:[^'\\\\]|\\\\.)+'|\"((?:[^\"\\\\\\n]|\\\\.)*)\"")
                .matcher(source);
        while (m.find()) {
            if (m.group(1) != null) {
                texts.add(m.group(1));
            }
        }
        return texts;
    }
}
