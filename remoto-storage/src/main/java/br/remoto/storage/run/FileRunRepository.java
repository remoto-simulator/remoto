package br.remoto.storage.run;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.text.Texts;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.Hashing;
import br.remoto.storage.Ids;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.StorageFiles;
import br.remoto.storage.StorageGuard;
import br.remoto.storage.UserId;
import br.remoto.storage.UserLocks;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** One folder per run: {@code runs/<runId>/{manifest.json, config.json, results/}}. */
public final class FileRunRepository implements RunRepository {

    private static final String MANIFEST = "manifest.json";
    private static final String CONFIG = "config.json";
    private static final String RESULTS = "results";
    private static final String RESULT_SUFFIX = ".csv.gz";
    /** The name of a result: what the engine writes (letters, digits, hyphen, underscore and point). */
    private static final java.util.regex.Pattern RESULT_NAME =
            java.util.regex.Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]{0,127}$");
    /** Limits of the import: files inside the .zip and total bytes after decompression. */
    static final int MAX_IMPORT_ENTRIES = 5_000;
    static final long MAX_IMPORT_BYTES = 2L * 1024 * 1024 * 1024;
    /** The limit of unpacked bytes of one import; a field only so that a test can lower it. */
    long maxImportBytes = MAX_IMPORT_BYTES;
    private static final int MAX_JSON_BYTES = 16 * 1024 * 1024;

    private final DataLayout layout;
    private final JsonCodec json;
    private final UserLocks locks;
    private final StorageGuard guard;

    public FileRunRepository(DataLayout layout, JsonCodec json, UserLocks locks) {
        this(layout, json, locks, StorageGuard.NONE);
    }

    public FileRunRepository(DataLayout layout, JsonCodec json, UserLocks locks, StorageGuard guard) {
        this.layout = layout;
        this.json = json;
        this.locks = locks;
        this.guard = guard;
    }

    @Override
    public RunManifest create(UserId owner, Scenario scenario, String engineVersion, String batchId,
                              List<String> without) {
        guard.requireRoom(owner);
        String runId = Ids.newId();
        byte[] config = json.toBytes(scenario);
        RunManifest manifest = new RunManifest(runId, owner.value(), scenario.id(), scenario.name(),
                Hashing.sha256Hex(config), scenario.seed(), engineVersion, RunStatus.QUEUED,
                Instant.now(), null, null, null, false, null, batchId,
                br.remoto.core.engine.legacy.LegacySettings.subjectSeedOf(scenario), without);
        return locks.withLock(owner, () -> {
            Path dir = layout.runDir(owner, runId);
            try {
                Files.createDirectories(dir.resolve(RESULTS));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            StorageFiles.writeAtomically(dir.resolve(CONFIG), config);
            json.writeAtomically(dir.resolve(MANIFEST), manifest);
            return manifest;
        });
    }

    @Override
    public void save(UserId owner, RunManifest manifest) {
        locks.withLock(owner, () -> {
            Path dir = layout.runDir(owner, manifest.runId());
            if (Files.isDirectory(dir)) {
                json.writeAtomically(dir.resolve(MANIFEST), manifest);
            }
            return null;
        });
    }

    @Override
    public Optional<RunManifest> find(UserId owner, String runId) {
        if (!Ids.isSafe(runId)) {
            return Optional.empty();
        }
        return readManifest(layout.runDir(owner, runId));
    }

    @Override
    public List<RunManifest> list(UserId owner) {
        return StorageFiles.subdirectories(layout.runsDir(owner)).stream()
                .map(this::readManifest)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(RunManifest::createdAt).reversed())
                .toList();
    }

    @Override
    public Optional<Scenario> config(UserId owner, String runId) {
        if (!Ids.isSafe(runId)) {
            return Optional.empty();
        }
        Path file = layout.runDir(owner, runId).resolve(CONFIG);
        return Files.isRegularFile(file) ? Optional.of(json.read(file, Scenario.class)) : Optional.empty();
    }

    @Override
    public Path resultsDir(UserId owner, String runId) {
        return layout.runDir(owner, runId).resolve(RESULTS);
    }

    @Override
    public List<String> resultNames(UserId owner, String runId) {
        if (!Ids.isSafe(runId)) {
            return List.of();
        }
        return StorageFiles.filesEndingWith(resultsDir(owner, runId), RESULT_SUFFIX).stream()
                .map(p -> p.getFileName().toString())
                .map(n -> n.substring(0, n.length() - RESULT_SUFFIX.length()))
                .toList();
    }

    @Override
    public List<RunManifest> findAllByStatus(Set<RunStatus> statuses) {
        return StorageFiles.subdirectories(layout.sessionsDir()).stream()
                .flatMap(userDir -> StorageFiles.subdirectories(userDir.resolve("runs")).stream())
                .map(this::readManifest)
                .flatMap(Optional::stream)
                .filter(m -> statuses.contains(m.status()))
                .toList();
    }

    @Override
    public boolean delete(UserId owner, String runId) {
        if (!Ids.isSafe(runId)) {
            return false;
        }
        return locks.withLock(owner, () -> {
            Path dir = layout.runDir(owner, runId);
            if (!Files.isDirectory(dir)) {
                return false;
            }
            StorageFiles.deleteRecursively(dir);
            return true;
        });
    }

    /** Empty if the run does not exist, or ceased to exist while it was read (deleted). */
    private Optional<RunManifest> readManifest(Path runDir) {
        Path file = runDir.resolve(MANIFEST);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(json.read(file, RunManifest.class));
        } catch (UncheckedIOException e) {
            if (e.getCause() instanceof java.nio.file.NoSuchFileException) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public void exportZip(UserId owner, String runId, OutputStream out) {
        if (!Ids.isSafe(runId)) {
            return;
        }
        Path dir = layout.runDir(owner, runId);
        if (!Files.isRegularFile(dir.resolve(MANIFEST))) {
            return;
        }
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String name : List.of(MANIFEST, CONFIG)) {
                Path file = dir.resolve(name);
                if (Files.isRegularFile(file)) {
                    zip.putNextEntry(new ZipEntry(name));
                    Files.copy(file, zip);
                    zip.closeEntry();
                }
            }
            for (Path file : StorageFiles.filesEndingWith(dir.resolve(RESULTS), RESULT_SUFFIX)) {
                String name = file.getFileName().toString();
                zip.putNextEntry(new ZipEntry(RESULTS + "/" + name.substring(0, name.length() - ".gz".length())));
                try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
                    in.transferTo(zip);
                }
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public RunManifest importZip(UserId owner, InputStream zip) {
        guard.requireRoom(owner);
        String runId = Ids.newId();
        Path dir = layout.runDir(owner, runId);
        byte[] manifestBytes = null;
        byte[] config = null;
        java.util.Set<String> results = new java.util.HashSet<>();
        try {
            Files.createDirectories(dir.resolve(RESULTS));
            long total = 0;
            int entries = 0;
            // the folder the run is in, inside the .zip: none in an exported run, the folder itself
            // (or the path to it) when someone zipped the folder of remoto run; known at the first
            // entry that belongs to a run
            String root = null;
            try (ZipInputStream in = new ZipInputStream(zip)) {
                for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                    if (entry.isDirectory()) {
                        continue;
                    }
                    if (++entries > MAX_IMPORT_ENTRIES) {
                        throw new IllegalArgumentException(Texts.text("import.zip.tooManyEntries", "too many "
                                + "files in the .zip (at most {0})", Integer.toString(MAX_IMPORT_ENTRIES)));
                    }
                    // some tools on Windows write the separator of the system
                    String path = entry.getName().replace('\\', '/');
                    if (isClutter(path)) {
                        continue;
                    }
                    String entryRoot = rootOf(path);
                    if (entryRoot == null) {
                        continue;
                    }
                    if (root == null) {
                        root = entryRoot;
                    } else if (!root.equals(entryRoot)) {
                        // a folder with several runs in it (a sweep, a whole area): bringing in the
                        // first one and saying "imported" would hide that the others were left out
                        throw new IllegalArgumentException(Texts.text("import.zip.severalRuns", "the .zip has "
                                + "more than one simulation: import one at a time"));
                    }
                    String name = path.substring(root.length());
                    if (name.equals(MANIFEST)) {
                        manifestBytes = readLimited(in, MAX_JSON_BYTES);
                        total += manifestBytes.length;
                    } else if (name.equals(CONFIG)) {
                        config = readLimited(in, MAX_JSON_BYTES);
                        total += config.length;
                    } else if (name.startsWith(RESULTS + "/") && (name.endsWith(".csv") || name.endsWith(RESULT_SUFFIX))) {
                        String result = resultOf(name);
                        if (!isResultName(result)) {
                            throw new IllegalArgumentException(Texts.text("import.zip.badResultName", "invalid "
                                    + "result name: {0}", path));
                        }
                        // a result comes as the export writes it (.csv) or as remoto run does (.csv.gz);
                        // either way what counts against the limit is what it unpacks to, and what is
                        // stored is compressed here, so a .gz that is not one is refused
                        try (InputStream content = name.endsWith(RESULT_SUFFIX) ? new GZIPInputStream(keepOpen(in)) : keepOpen(in);
                             OutputStream out = new GZIPOutputStream(
                                     Files.newOutputStream(dir.resolve(RESULTS).resolve(result + RESULT_SUFFIX)))) {
                            total += copyLimited(content, out, maxImportBytes - total);
                        }
                        results.add(result);
                    }
                    if (total > maxImportBytes) {
                        throw new IllegalArgumentException(Texts.text("import.zip.tooLarge", "the unpacked .zip "
                                + "is larger than 2 GB"));
                    }
                }
            }
            if (manifestBytes == null || config == null) {
                throw new IllegalArgumentException(Texts.text("import.zip.notRun", "not a simulation: "
                        + "manifest.json or config.json is missing"));
            }
            RunManifest original;
            try {
                original = json.fromBytes(manifestBytes, RunManifest.class);
                json.fromBytes(config, Scenario.class);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(Texts.text("import.zip.unreadable", "manifest.json or "
                        + "config.json cannot be read"));
            }
            if (original.status() == null || !original.status().isTerminal()) {
                throw new IllegalArgumentException(Texts.text("import.zip.notFinished", "only finished "
                        + "simulations can be imported"));
            }
            // a group this version does not know could not be run again: refused here, with the name of it
            OutputGroup.parse(original.leftOut());
            if (!Hashing.sha256Hex(config).equals(original.scenarioSha256())) {
                throw new IllegalArgumentException(Texts.text("import.zip.configMismatch", "config.json does not "
                        + "match the manifest"));
            }
            if (results.isEmpty() && original.status() == RunStatus.DONE) {
                throw new IllegalArgumentException(Texts.text("import.zip.noResults", "the simulation has no "
                        + "results"));
            }
            RunManifest imported = new RunManifest(runId, owner.value(), original.scenarioId(),
                    original.scenarioName(), original.scenarioSha256(), original.seed(), original.engineVersion(),
                    original.status(), original.createdAt(), original.startedAt(), original.finishedAt(),
                    original.error(), false, true, null, original.subjectSeed(), original.without());
            byte[] configBytes = config;
            return locks.withLock(owner, () -> {
                // the results were written outside the lock (a large .zip takes long); if the area
                // was deleted meanwhile, writing the manifest now would bring back a run without
                // its results, in an area its owner asked to delete
                if (!Files.isDirectory(dir.resolve(RESULTS))) {
                    throw new IllegalStateException("the area was deleted during the import");
                }
                StorageFiles.writeAtomically(dir.resolve(CONFIG), configBytes);
                json.writeAtomically(dir.resolve(MANIFEST), imported); // last: without it, the run does not show up
                return imported;
            });
        } catch (IOException e) {
            StorageFiles.deleteRecursively(dir);
            throw new IllegalArgumentException(Texts.text("import.zip.cannotRead", "the .zip could not be read: "
                    + "{0}", String.valueOf(e.getMessage())), e);
        } catch (RuntimeException e) {
            StorageFiles.deleteRecursively(dir);
            throw e;
        }
    }

    /**
     * The folder a run is in inside a .zip, from one entry of it: empty for {@code manifest.json},
     * {@code config.json} or {@code results/<name>.csv[.gz]} at the top of the .zip (an exported run),
     * the path before them when they are inside folders (the folder of {@code remoto run} zipped as
     * it is, from wherever it was zipped), null for an entry that is not of a run.
     */
    static String rootOf(String path) {
        for (String file : List.of(MANIFEST, CONFIG)) {
            if (path.equals(file) || path.endsWith("/" + file)) {
                return path.substring(0, path.length() - file.length());
            }
        }
        int file = path.lastIndexOf('/');
        if (file > 0) {
            int folder = path.lastIndexOf('/', file - 1) + 1;
            if (resultOf(path.substring(folder)) != null) {
                return path.substring(0, folder);
            }
        }
        return null;
    }

    /**
     * What macOS adds to a .zip beside the files of a folder: the {@code __MACOSX} tree, with a
     * {@code ._name} for each file, and hidden files such as {@code .DS_Store}. They are not of the
     * run, and taking {@code __MACOSX/folder/} for a second run would refuse every .zip made there.
     */
    private static boolean isClutter(String path) {
        return path.startsWith("__MACOSX/") || path.substring(path.lastIndexOf('/') + 1).startsWith(".");
    }

    /** The name of the result in {@code results/<name>.csv} or {@code results/<name>.csv.gz}, or null. */
    private static String resultOf(String name) {
        if (!name.startsWith(RESULTS + "/")) {
            return null;
        }
        String file = name.substring(RESULTS.length() + 1);
        for (String suffix : List.of(RESULT_SUFFIX, ".csv")) {
            if (file.endsWith(suffix)) {
                return file.substring(0, file.length() - suffix.length());
            }
        }
        return null;
    }

    private static boolean isResultName(String result) {
        return result != null && RESULT_NAME.matcher(result).matches() && !result.contains("..");
    }

    /** The entry of the .zip as a stream of its own: closing it leaves the .zip open for the next entry. */
    private static InputStream keepOpen(InputStream in) {
        return new java.io.FilterInputStream(in) {
            @Override
            public void close() {
                // the ZipInputStream is closed by importZip
            }
        };
    }

    private static byte[] readLimited(InputStream in, int max) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        copyLimited(in, out, max);
        return out.toByteArray();
    }

    private static long copyLimited(InputStream in, OutputStream out, long max) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long copied = 0;
        for (int n; (n = in.read(buffer)) > 0; ) {
            copied += n;
            if (copied > max) {
                throw new IllegalArgumentException(Texts.text("import.zip.entryTooLarge", "a file inside the "
                        + ".zip is too large"));
            }
            out.write(buffer, 0, n);
        }
        return copied;
    }
}
