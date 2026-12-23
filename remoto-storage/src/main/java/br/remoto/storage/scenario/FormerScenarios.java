package br.remoto.storage.scenario;

import br.remoto.storage.JsonCodec;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The ids that public scenarios had and do not have any more: of the scenarios that left (issue #195) and
 * of those that have a new name (issue #193). Each says what to use now and the last release that has it,
 * so that who asks for one, in a link, a script or a saved command, is told so instead of "not found".
 *
 * <p>The table is data, {@code former-scenarios.json} beside this class, and goes inside the jar: the
 * command line reads scenarios from any folder, and the folder it reads may not be that of the
 * repository. pyremoto has a copy, which its tests compare with this one.
 */
public final class FormerScenarios {

    /**
     * One id that is not in use any more.
     *
     * @param id          the id it had
     * @param code        the code of the scenario; that of one that left (A30) no other takes
     * @param reason      {@link #WITHDRAWN} or {@link #RENAMED}
     * @param use         the id of the public scenario to use now: the same one, if it was renamed
     * @param lastRelease the last release that has the id
     */
    public record Former(String id, String code, String reason, String use, String lastRelease) {

        /** Whether the scenario is still here, under the name in {@link #use()}. */
        public boolean renamed() {
            return RENAMED.equals(reason);
        }
    }

    /** The scenario left (issue #195). */
    public static final String WITHDRAWN = "withdrawn";

    /** The scenario has another name (issue #193). */
    public static final String RENAMED = "renamed";

    /** The file: what it is, and the scenarios. */
    record Table(String about, List<Former> scenarios) {
    }

    private static final String FILE = "former-scenarios.json";

    private static final Map<String, Former> BY_ID = read();

    private FormerScenarios() {
    }

    private static Map<String, Former> read() {
        try (InputStream in = FormerScenarios.class.getResourceAsStream(FILE)) {
            Table table = new JsonCodec().fromBytes(in.readAllBytes(), Table.class);
            Map<String, Former> byId = new LinkedHashMap<>();
            table.scenarios().forEach(f -> byId.put(f.id(), f));
            return Collections.unmodifiableMap(byId);
        } catch (IOException e) {
            throw new UncheckedIOException(FILE, e);
        }
    }

    /** Every id not in use any more: those of the scenarios that left, then those with a new name. */
    public static Map<String, Former> all() {
        return BY_ID;
    }

    /** What became of this id, if it is not in use any more. */
    public static Optional<Former> find(String id) {
        return Optional.ofNullable(id == null ? null : BY_ID.get(id));
    }

    /**
     * The id that the scenario of {@code id} has now: another one if it was renamed (issue #193), and
     * otherwise {@code id} itself, of a scenario that left too. A run keeps the id it ran under, and this
     * leads from it to the scenario.
     */
    public static String current(String id) {
        return find(id).filter(Former::renamed).map(Former::use).orElse(id);
    }

    /**
     * The former scenario whose file this path names, when there is no file there: a file that exists
     * is whoever's it is, a copy of the scenario kept from an earlier release for instance, and it runs.
     */
    public static Optional<Former> missing(Path file) {
        if (file.getFileName() == null || Files.exists(file)) {
            return Optional.empty();
        }
        String name = file.getFileName().toString();
        return find(name.endsWith(".json") ? name.substring(0, name.length() - ".json".length()) : name);
    }

    /** The codes of the scenarios that left, which stay reserved: a text that cites A30 never comes to mean another scenario. */
    public static Set<String> codes() {
        return BY_ID.values().stream().filter(f -> !f.renamed()).map(Former::code).collect(Collectors.toUnmodifiableSet());
    }
}
