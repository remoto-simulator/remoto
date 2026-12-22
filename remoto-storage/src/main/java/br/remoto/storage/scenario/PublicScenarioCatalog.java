package br.remoto.storage.scenario;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.Ids;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.StorageFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Cenários públicos (o antigo usuário "guest"): arquivos JSON versionados no Git, só leitura.
 * O id é o nome do arquivo, por exemplo {@code scenarios/remoto-17-default-soleus-contraction.json}.
 */
public final class PublicScenarioCatalog {

    /** The folder, inside that of the public scenarios, of the lists of changes of the calibrated clones. */
    public static final String CALIBRATED = "calibrated";

    /** The ending of a list of changes: {@code calibrated/<id of the clone>.diff.json}. */
    public static final String DIFF = ".diff.json";

    private final DataLayout layout;
    private final JsonCodec json;

    public PublicScenarioCatalog(DataLayout layout, JsonCodec json) {
        this.layout = layout;
        this.json = json;
    }

    public List<Scenario> list() {
        return StorageFiles.filesEndingWith(layout.publicScenariosDir(), ".json").stream()
                .map(this::load)
                .toList();
    }

    public Optional<Scenario> find(String id) {
        if (!Ids.isSafe(id)) {
            return Optional.empty();
        }
        Path file = layout.publicScenariosDir().resolve(id + ".json");
        return Files.isRegularFile(file) ? Optional.of(load(file)) : Optional.empty();
    }

    /** Whether a public scenario with this id exists, without reading it. */
    public boolean exists(String id) {
        return Ids.isSafe(id) && Files.isRegularFile(layout.publicScenariosDir().resolve(id + ".json"));
    }

    /**
     * A number that changes when a file of the folder is added, removed or rewritten (name, size and
     * time of change), so that who keeps what {@link #list()} gave knows when to read it again
     * without reading it: the list is 46 files and 6.5 MB of JSON.
     */
    public long signature() {
        long signature = 17;
        List<Path> files = new java.util.ArrayList<>(StorageFiles.filesEndingWith(layout.publicScenariosDir(), ".json"));
        files.addAll(StorageFiles.filesEndingWith(layout.publicScenariosDir().resolve(CALIBRATED), DIFF));
        for (Path file : files) {
            signature = 31 * signature + file.getFileName().toString().hashCode();
            try {
                signature = 31 * signature + Files.getLastModifiedTime(file).toMillis();
                signature = 31 * signature + Files.size(file);
            } catch (IOException e) {
                signature = 31 * signature - 1;
            }
        }
        return signature;
    }

    /**
     * The calibrated clones and the public scenario each is written from (issue #169): the id of each
     * {@code calibrated/<id>.diff.json} and its field {@code from}. A scenario is calibrated when it
     * has that file, the list of the changes made to its original, each with its source; the list of
     * the page puts it at the top of its group, and the others in "Legacy". The id of a clone whose
     * scenario is not in the folder is kept too: who reads the map asks only for the ones it shows.
     */
    public Map<String, String> calibratedFrom() {
        Map<String, String> from = new TreeMap<>();
        for (Path file : StorageFiles.filesEndingWith(layout.publicScenariosDir().resolve(CALIBRATED), DIFF)) {
            String name = file.getFileName().toString();
            Object original = json.read(file, Map.class).get("from");
            if (original instanceof String id) {
                from.put(name.substring(0, name.length() - DIFF.length()), id);
            }
        }
        return Collections.unmodifiableMap(from);
    }

    /**
     * The ids of the calibrated clones not yet compared with people (issue #170): those whose list
     * of changes says {@code "compared": false}. They carry the calibrated profile and the protocol
     * of their task, and the page marks them apart until a row of the validity matrix compares them.
     */
    public java.util.Set<String> notCompared() {
        java.util.Set<String> ids = new java.util.TreeSet<>();
        for (Path file : StorageFiles.filesEndingWith(layout.publicScenariosDir().resolve(CALIBRATED), DIFF)) {
            String name = file.getFileName().toString();
            if (Boolean.FALSE.equals(json.read(file, Map.class).get("compared"))) {
                ids.add(name.substring(0, name.length() - DIFF.length()));
            }
        }
        return Collections.unmodifiableSet(ids);
    }

    private Scenario load(Path file) {
        String name = file.getFileName().toString();
        return json.read(file, Scenario.class).withId(name.substring(0, name.length() - ".json".length()));
    }
}
