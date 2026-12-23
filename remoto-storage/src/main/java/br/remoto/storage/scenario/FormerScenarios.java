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
 * The public scenarios that are not in this version any more, by the id they had (issue #195): what to
 * use instead of each and the last release that has it, so that who asks for one, in a link, a script or
 * a saved command, is told so instead of "not found".
 *
 * <p>The table is data, {@code former-scenarios.json} beside this class, and goes inside the jar: the
 * command line reads scenarios from any folder, and the folder it reads may not be that of the
 * repository. pyremoto has a copy, which its tests compare with this one.
 */
public final class FormerScenarios {

    /**
     * One scenario that left.
     *
     * @param id          the id it had
     * @param code        the code it had (A30), which no other scenario takes
     * @param reason      why it is not here: "withdrawn"
     * @param use         the id of the public scenario to use instead
     * @param lastRelease the last release that has it
     */
    public record Former(String id, String code, String reason, String use, String lastRelease) {
    }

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

    /** Every scenario that left, by the id it had, in the order of the codes. */
    public static Map<String, Former> all() {
        return BY_ID;
    }

    /** The scenario that left with this id, if there is one. */
    public static Optional<Former> find(String id) {
        return Optional.ofNullable(id == null ? null : BY_ID.get(id));
    }

    /**
     * The scenario that left whose file this path names, when there is no file there: a file that exists
     * is whoever's it is, a copy of the scenario kept from an earlier release for instance, and it runs.
     */
    public static Optional<Former> missing(Path file) {
        if (file.getFileName() == null || Files.exists(file)) {
            return Optional.empty();
        }
        String name = file.getFileName().toString();
        return find(name.endsWith(".json") ? name.substring(0, name.length() - ".json".length()) : name);
    }

    /** The codes that stay reserved: a text that cites A30 never comes to mean another scenario. */
    public static Set<String> codes() {
        return BY_ID.values().stream().map(Former::code).collect(Collectors.toUnmodifiableSet());
    }
}
