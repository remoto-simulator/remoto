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
 * O id é o nome do arquivo, por exemplo {@code scenarios/legacy-soleus-contraction.json}.
 */
public final class PublicScenarioCatalog {

    /** The folder, inside that of the public scenarios, of the lists of changes of the calibrated clones. */
    public static final String CALIBRATED = "calibrated";

    /**
     * What the id of a legacy scenario starts with (issue #193): one with the parameters of the model as
     * published. The others have calibrated parameters, but for those of {@link #TO_COMPARE}.
     */
    public static final String LEGACY = "legacy-";

    /**
     * The scenarios that are neither legacy nor calibrated (issue #194): each keeps, on purpose, published values
     * that the calibration replaced, so that the comparisons made with it can be repeated. The list shows them
     * with the legacy ones and without the mark of a calibrated scenario, because a new study does not start from them.
     */
    public static final java.util.Set<String> TO_COMPARE = java.util.Set.of("h-reflex-m-wave-published-ia");

    /** The ending of a list of changes: {@code calibrated/<id of the clone>.diff.json}. */
    public static final String DIFF = ".diff.json";

    /**
     * Where a public scenario comes from, the field {@code origin} of its file (issue #193). It is about
     * the public scenario and not about what it simulates, so it is not part of {@link Scenario}: a copy
     * and the configuration kept with a run do not carry it.
     *
     * @param name   the id it had until release 4.9.0, or null for one that is newer
     * @param title  the title it had, when that changed too; otherwise null
     * @param source "ReMoto" for the original database, or the program, with the example, subject or issue
     * @param number the number of its configuration in the original database, which papers cite, or null
     * @param from   the public scenario a calibrated one is written from, or null
     * @param model  the model whose parameters it takes, with its version (issue #189), or null
     */
    public record Origin(String name, String title, String source, Integer number, String from, Model model) {
    }

    /**
     * A set of parameters with a name and a version, that of a profile of {@code calibrated/profiles/}.
     *
     * @param name    as the profile writes it, in English
     * @param version a whole number, from 1: any change of a value makes the next one
     * @param status  "under test" until the model passes its gate
     */
    public record Model(String name, int version, String status) {
    }

    /** The file, in the folder of the lists of changes, that says the layer of each scenario (issue #189). */
    public static final String LAYERS = "layers.json";

    /**
     * The layers of the public scenarios (issue #189). A scenario in none of the three is a legacy one. The texts are
     * in English; the page has those of its language.
     *
     * @param main     the ids of the main scenarios, in the order the list shows them
     * @param variants the scenarios that change something in the person: for each id, what it changes, by the key of
     *                 its list of changes
     * @param others   the other experiments on the same model, which change nothing in the person: for each id, why it
     *                 is not a main one
     */
    public record Layers(List<String> main, Map<String, Map<String, String>> variants, Map<String, String> others) {

        /** With no file, or with a part of it missing, that part is empty. */
        public Layers {
            main = main == null ? List.of() : List.copyOf(main);
            variants = variants == null ? Map.of() : Collections.unmodifiableMap(new java.util.LinkedHashMap<>(variants));
            others = others == null ? Map.of() : Collections.unmodifiableMap(new java.util.LinkedHashMap<>(others));
        }
    }

    /** The file of a scenario, read only for its origin. */
    private record WithOrigin(Origin origin) {
    }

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
        files.addAll(StorageFiles.filesEndingWith(layout.publicScenariosDir().resolve(CALIBRATED), LAYERS));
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

    /** Whether a public scenario is a legacy one, by its id: {@link #LEGACY}. */
    public static boolean isLegacy(String id) {
        return id.startsWith(LEGACY);
    }

    /** Whether a new study may start from a public scenario: neither a legacy one nor one of {@link #TO_COMPARE}. */
    public static boolean isCalibrated(String id) {
        return !isLegacy(id) && !TO_COMPARE.contains(id);
    }

    /** The origin of each public scenario, by its id; one whose file has none is not in the map. */
    public Map<String, Origin> origins() {
        Map<String, Origin> origins = new TreeMap<>();
        for (Path file : StorageFiles.filesEndingWith(layout.publicScenariosDir(), ".json")) {
            Origin origin = json.read(file, WithOrigin.class).origin();
            if (origin != null) {
                String name = file.getFileName().toString();
                origins.put(name.substring(0, name.length() - ".json".length()), origin);
            }
        }
        return Collections.unmodifiableMap(origins);
    }

    /**
     * The calibrated clones and the public scenario each is written from (issue #169): the id of each
     * {@code calibrated/<id>.diff.json} and its field {@code from}. That file is the list of the
     * changes made to the original, each with its source. The id of a clone whose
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

    /** The layer of each scenario, from {@link #LAYERS}; with no such file, every layer is empty. */
    public Layers layers() {
        Path file = layout.publicScenariosDir().resolve(CALIBRATED).resolve(LAYERS);
        return Files.isRegularFile(file) ? json.read(file, Layers.class) : new Layers(null, null, null);
    }

    private Scenario load(Path file) {
        String name = file.getFileName().toString();
        return json.read(file, Scenario.class).withId(name.substring(0, name.length() - ".json".length()));
    }
}
