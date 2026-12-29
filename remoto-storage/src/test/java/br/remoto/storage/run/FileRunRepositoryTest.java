package br.remoto.storage.run;

import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.UserLocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static br.remoto.storage.StorageTestSupport.scenario;
import static br.remoto.storage.StorageTestSupport.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileRunRepositoryTest {

    @TempDir
    Path data;

    private FileRunRepository runs;
    private final UserId ana = user("ana");
    private final UserId outraSessao = UserId.newSession();

    @BeforeEach
    void setUp() {
        runs = new FileRunRepository(new DataLayout(data, data.resolve("public")), new JsonCodec(), new UserLocks());
    }

    @Test
    void criaExecucaoComCopiaDaConfiguracao() {
        RunManifest m = runs.create(ana, scenario("Reflexo H"), "motor-1");

        assertThat(m.status()).isEqualTo(RunStatus.QUEUED);
        assertThat(m.seed()).isEqualTo(42);
        assertThat(runs.find(ana, m.runId())).contains(m);
        assertThat(runs.config(ana, m.runId())).hasValueSatisfying(c -> assertThat(c.name()).isEqualTo("Reflexo H"));
        assertThat(runs.find(user("bruno"), m.runId())).isEmpty();
    }

    @Test
    void gravaELeResultadosCsvGz() throws Exception {
        RunManifest m = runs.create(ana, scenario("x"), "motor-1");
        Path dir = runs.resultsDir(ana, m.runId());

        new CsvGzResultSink(dir).series("forca-SOL", "N", new double[]{0, 1, 2}, new double[]{0.5, 1.5, 2.5});

        assertThat(runs.resultNames(ana, m.runId())).containsExactly("forca-SOL");
        try (InputStream in = ResultFiles.openCsv(dir, "forca-SOL")) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                    .isEqualTo("t_ms,valor[N]\n0.0,0.5\n1.0,1.5\n2.0,2.5\n");
        }
        assertThat(ResultFiles.read(dir, "forca-SOL", 2).x()).containsExactly(0.0, 2.0);
    }

    @Test
    void encontraExecucoesInterrompidasDeTodasAsSessoes() {
        RunManifest daAna = runs.create(ana, scenario("a"), "motor-1");
        RunManifest daOutra = runs.create(outraSessao, scenario("b"), "motor-1");
        runs.save(outraSessao, daOutra.running(Instant.now()));
        RunManifest terminada = runs.create(ana, scenario("c"), "motor-1");
        runs.save(ana, terminada.running(Instant.now()).finished(RunStatus.DONE, Instant.now(), null));

        assertThat(runs.findAllByStatus(EnumSet.of(RunStatus.QUEUED, RunStatus.RUNNING)))
                .extracting(RunManifest::runId)
                .containsExactlyInAnyOrder(daAna.runId(), daOutra.runId());
    }

    /**
     * Enquanto uma simulação roda, o manifesto é regravado (troca atômica por cima). No Windows,
     * quem lê nessa hora podia não achar o arquivo e a página respondia 500; a leitura tenta de novo.
     */
    @Test
    void lerOManifestoEnquantoEleEhRegravadoNaoFalha() throws Exception {
        RunManifest m = runs.create(ana, scenario("a"), "motor-1");
        java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
        Thread writer = Thread.ofPlatform().start(() -> {
            for (int i = 0; i < 400 && !stop.get(); i++) {
                runs.save(ana, m.running(Instant.now()));
            }
        });
        try {
            for (int i = 0; i < 400; i++) {
                assertThat(runs.find(ana, m.runId())).isPresent();
                assertThat(runs.list(ana)).hasSize(1);
            }
        } finally {
            stop.set(true);
            writer.join();
        }
    }

    @Test
    void naoRessuscitaExecucaoApagada() {
        RunManifest m = runs.create(ana, scenario("x"), "motor-1");
        assertThat(runs.delete(ana, m.runId())).isTrue();

        runs.save(ana, m.running(Instant.now()));

        assertThat(runs.find(ana, m.runId())).isEmpty();
    }

    /** No Windows, regravar o manifesto enquanto outra thread o lê falhava com AccessDenied. */
    @Test
    void regravaOManifestoEnquantoOutraThreadLe() throws Exception {
        RunManifest m = runs.create(ana, scenario("x"), "motor-1");
        java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicReference<Throwable> readerError = new java.util.concurrent.atomic.AtomicReference<>();
        Thread reader = Thread.ofPlatform().start(() -> {
            while (!stop.get()) {
                try {
                    runs.find(ana, m.runId());
                } catch (RuntimeException e) {
                    readerError.set(e);
                }
            }
        });
        try {
            for (int i = 0; i < 300; i++) {
                runs.save(ana, m.withPinned(i % 2 == 0));
            }
        } finally {
            stop.set(true);
            reader.join();
        }

        assertThat(readerError.get()).isNull();
        assertThat(runs.find(ana, m.runId())).hasValueSatisfying(r -> assertThat(r.pinned()).isFalse());
    }

    /**
     * The folder {@code remoto run} writes keeps each result as {@code .csv.gz}, and the import only
     * counted {@code results/*.csv}: the folder zipped as it is was refused with "the simulation has
     * no results". It comes in now, with the same results as the .zip the export writes.
     */
    @Test
    void importsTheFolderOfRemotoRunZippedAsItIs() throws Exception {
        RunManifest original = finishedRun();
        ByteArrayOutputStream exported = new ByteArrayOutputStream();
        runs.exportZip(ana, original.runId(), exported);

        RunManifest fromExport = runs.importZip(user("bruno"), new ByteArrayInputStream(exported.toByteArray()));
        RunManifest fromFolder = runs.importZip(user("bruno"), new ByteArrayInputStream(zipOfFolder(original, "", '/', false)));

        assertThat(fromFolder.runId()).isNotEqualTo(original.runId()).isNotEqualTo(fromExport.runId());
        assertThat(fromFolder.status()).isEqualTo(RunStatus.DONE);
        assertThat(fromFolder.imported()).isTrue();
        assertThat(fromFolder.scenarioSha256()).isEqualTo(original.scenarioSha256());
        assertThat(runs.resultNames(user("bruno"), fromFolder.runId()))
                .containsExactlyInAnyOrder("forca-SOL", "emg-SOL")
                .containsExactlyInAnyOrderElementsOf(runs.resultNames(user("bruno"), fromExport.runId()));
        for (String name : List.of("forca-SOL", "emg-SOL")) {
            assertThat(csv(user("bruno"), fromFolder, name))
                    .isEqualTo(csv(ana, original, name))
                    .isEqualTo(csv(user("bruno"), fromExport, name));
        }
    }

    /**
     * Zipping a folder puts the folder itself in the .zip, and the path to it when it is zipped from
     * above. The run is found wherever it is, whatever the folder is called (even {@code results},
     * with a result before the manifest), with the separator Compress-Archive of Windows PowerShell
     * writes, and beside entries that are not of the run.
     */
    /** The groups a run left out come with it (issue #255); one this version does not know is refused by its name. */
    @Test
    void anImportKeepsWhatTheRunLeftOutAndRefusesAnUnknownGroup() throws Exception {
        for (String group : List.of("emg", "spindle")) {
            RunManifest m = runs.create(ana, scenario("x"), "motor-1", null, List.of(group));
            new CsvGzResultSink(runs.resultsDir(ana, m.runId())).series("forca-SOL", "N", new double[] {0}, new double[] {1});
            runs.save(ana, m.running(Instant.now()).finished(RunStatus.DONE, Instant.now(), null));
            ByteArrayOutputStream zip = new ByteArrayOutputStream();
            runs.exportZip(ana, m.runId(), zip);
            ByteArrayInputStream in = new ByteArrayInputStream(zip.toByteArray());
            if (group.equals("emg")) {
                assertThat(runs.importZip(user("bruno"), in).without()).containsExactly("emg");
            } else {
                assertThatThrownBy(() -> runs.importZip(user("bruno"), in)).isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("spindle");
            }
        }
    }

    @Test
    void importsARunInsideFoldersOfTheZip() throws Exception {
        RunManifest original = finishedRun();
        String expected = csv(ana, original, "forca-SOL");

        for (byte[] zip : List.of(
                zipOfFolder(original, "minha-simulacao/", '/', false),
                zipOfFolder(original, "results/", '/', true),
                zipOfFolder(original, "resultados/minha-simulacao/", '/', false),
                zipOfFolder(original, "soleus/", '\\', false))) {
            RunManifest imported = runs.importZip(user("bruno"), new ByteArrayInputStream(zip));

            assertThat(runs.resultNames(user("bruno"), imported.runId())).containsExactlyInAnyOrder("forca-SOL", "emg-SOL");
            assertThat(csv(user("bruno"), imported, "forca-SOL")).isEqualTo(expected);
        }
        assertThat(FileRunRepository.rootOf("manifest.json")).isEmpty();
        assertThat(FileRunRepository.rootOf("results/forca-SOL.csv")).isEmpty();
        assertThat(FileRunRepository.rootOf("results/manifest.json")).isEqualTo("results/");
        assertThat(FileRunRepository.rootOf("results/results/forca-SOL.csv.gz")).isEqualTo("results/");
        assertThat(FileRunRepository.rootOf("a/b/results/forca-SOL.csv")).isEqualTo("a/b/");
        assertThat(FileRunRepository.rootOf("a/b/config.json")).isEqualTo("a/b/");
        assertThat(FileRunRepository.rootOf("a/results/b/forca-SOL.csv")).isNull();
        assertThat(FileRunRepository.rootOf("__MACOSX/soleus/._manifest.json")).isNull();
        assertThat(FileRunRepository.rootOf("notes.txt")).isNull();
    }

    /**
     * The limit of the import is on what the .zip unpacks to. A result that comes compressed counts
     * by what it expands to, not by the few bytes it has in the .zip, and a refused import leaves
     * nothing behind.
     */
    @Test
    void refusesACompressedResultThatUnpacksBeyondTheLimit() throws Exception {
        RunManifest original = finishedRun();
        double[] t = new double[20_000];
        new CsvGzResultSink(runs.resultsDir(ana, original.runId())).series("angulo", "graus", t, t);
        byte[] zip = zipOfFolder(original, "", '/', false);
        assertThat(zip.length).isLessThan(8_192);

        runs.maxImportBytes = 8_192;
        assertThatThrownBy(() -> runs.importZip(user("bruno"), new ByteArrayInputStream(zip)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(".zip");
        assertThat(runs.list(user("bruno"))).isEmpty();

        runs.maxImportBytes = FileRunRepository.MAX_IMPORT_BYTES;
        RunManifest imported = runs.importZip(user("bruno"), new ByteArrayInputStream(zip));
        assertThat(csv(user("bruno"), imported, "angulo")).isEqualTo(csv(ana, original, "angulo"));
    }

    /**
     * A folder with several runs in it (the runs of a sweep, a whole area) is refused: importing
     * the first and answering "imported" would hide that the others stayed out.
     */
    @Test
    void refusesAZipWithMoreThanOneRun() throws Exception {
        RunManifest first = finishedRun();
        RunManifest second = finishedRun();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (RunManifest m : List.of(first, second)) {
                try (var in = new java.util.zip.ZipInputStream(
                        new ByteArrayInputStream(zipOfFolder(m, "runs/" + m.runId() + "/", '/', false)))) {
                    for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                        if (e.getName().startsWith("runs/")) {
                            zip.putNextEntry(new ZipEntry(e.getName()));
                            in.transferTo(zip);
                            zip.closeEntry();
                        }
                    }
                }
            }
        }

        assertThatThrownBy(() -> runs.importZip(user("bruno"), new ByteArrayInputStream(bytes.toByteArray())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("more than one simulation");
        assertThat(runs.list(user("bruno"))).isEmpty();
    }

    /** A result with a name the engine would not write is refused, in either format, not left out. */
    @Test
    void refusesAResultWithAnInvalidName() throws Exception {
        RunManifest original = finishedRun();
        Path results = runs.resultsDir(ana, original.runId());
        Files.copy(results.resolve("forca-SOL.csv.gz"), results.resolve("forca SOL.csv.gz"));

        assertThatThrownBy(() -> runs.importZip(user("bruno"),
                new ByteArrayInputStream(zipOfFolder(original, "soleus/", '/', false))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalid result name: soleus/results/forca SOL.csv.gz");
        assertThat(runs.list(user("bruno"))).isEmpty();
    }

    @Test
    void refusesAResultNamedGzThatIsNotCompressed() throws Exception {
        RunManifest original = finishedRun();
        Files.write(runs.resultsDir(ana, original.runId()).resolve("falso.csv.gz"),
                "t_ms,valor[N]\n0.0,1.0\n".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> runs.importZip(user("bruno"),
                new ByteArrayInputStream(zipOfFolder(original, "", '/', false))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(".zip");
        assertThat(runs.list(user("bruno"))).isEmpty();
    }

    /** A finished run of ana with two results. */
    /**
     * The seed of the subject of the scenario (its settings "subjectSeed", issue #123) goes into the
     * manifest and stays there through the run, a pin and an export; a scenario without one writes
     * the manifest as before, without the key.
     */
    @Test
    void theManifestNamesTheSeedOfTheSubject() throws Exception {
        br.remoto.core.scenario.Scenario subject = new br.remoto.core.scenario.Scenario(null, "s", "teste",
                br.remoto.core.scenario.Scenario.CURRENT_SCHEMA_VERSION, 42, 100, 0.05,
                br.remoto.core.scenario.Scenario.ENGINE_LEGACY,
                java.util.Map.of("format", "remoto-legacy-db/1", "settings", java.util.Map.of("subjectSeed", 7)));
        RunManifest m = runs.create(ana, subject, "motor-1");
        assertThat(m.subjectSeed()).isEqualTo(7L);
        CsvGzResultSink sink = new CsvGzResultSink(runs.resultsDir(ana, m.runId()));
        sink.series("forca-SOL", "N", new double[]{0, 1}, new double[]{0.5, 1.5});
        runs.save(ana, m.running(Instant.now()).finished(RunStatus.DONE, Instant.now(), null).withPinned(true));
        assertThat(runs.find(ana, m.runId())).hasValueSatisfying(r -> assertThat(r.subjectSeed()).isEqualTo(7L));
        ByteArrayOutputStream exported = new ByteArrayOutputStream();
        runs.exportZip(ana, m.runId(), exported);
        assertThat(runs.importZip(user("bruno"), new ByteArrayInputStream(exported.toByteArray())).subjectSeed())
                .isEqualTo(7L);

        RunManifest plain = runs.create(ana, scenario("x"), "motor-1");
        assertThat(plain.subjectSeed()).isNull();
        try (Stream<Path> files = Files.walk(data)) {
            Path manifest = files.filter(f -> f.endsWith("manifest.json") && f.getParent().endsWith(plain.runId()))
                    .findFirst().orElseThrow();
            assertThat(Files.readString(manifest)).doesNotContain("subjectSeed").contains("\"seed\"");
        }
    }

    private RunManifest finishedRun() throws Exception {
        RunManifest m = runs.create(ana, scenario("x"), "motor-1");
        CsvGzResultSink sink = new CsvGzResultSink(runs.resultsDir(ana, m.runId()));
        sink.series("forca-SOL", "N", new double[]{0, 1, 2}, new double[]{0.5, 1.5, 2.5});
        sink.series("emg-SOL", "mV", new double[]{0, 1, 2}, new double[]{0.1, -0.2, 0.3});
        RunManifest done = m.running(Instant.now()).finished(RunStatus.DONE, Instant.now(), null);
        runs.save(ana, done);
        return done;
    }

    /**
     * The folder of the run zipped as it is on disk, which is how {@code remoto run} leaves it, with
     * the results as {@code .csv.gz}: under {@code root} inside the .zip, with the given separator,
     * the results before the manifest if asked, and with entries that are not of the run, among
     * them the ones macOS adds.
     */
    private byte[] zipOfFolder(RunManifest m, String root, char separator, boolean resultsFirst) throws Exception {
        Path dir = runs.resultsDir(ana, m.runId()).getParent();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes); Stream<Path> walk = Files.walk(dir)) {
            for (String clutter : List.of("__MACOSX/soleus/._manifest.json", "__MACOSX/soleus/results/._forca-SOL.csv.gz",
                    "__MACOSX/soleus/manifest.json", root + ".DS_Store", root + "results/._emg-SOL.csv.gz", "notes.txt")) {
                zip.putNextEntry(new ZipEntry(clutter));
                zip.closeEntry();
            }
            Comparator<Path> order = Comparator.naturalOrder();
            for (Path file : walk.filter(Files::isRegularFile).sorted(resultsFirst ? order.reversed() : order).toList()) {
                String name = root + dir.relativize(file).toString().replace('\\', '/');
                zip.putNextEntry(new ZipEntry(name.replace('/', separator)));
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private String csv(UserId owner, RunManifest m, String name) throws Exception {
        try (InputStream in = ResultFiles.openCsv(runs.resultsDir(owner, m.runId()), name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
