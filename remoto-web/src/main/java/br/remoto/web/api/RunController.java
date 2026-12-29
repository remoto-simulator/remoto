package br.remoto.web.api;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.ResultFiles;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.storage.run.RunStatus;
import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.web.i18n.Messages;
import br.remoto.web.results.LeftOut;
import br.remoto.web.security.Caller;
import br.remoto.web.sim.NwbExport;
import br.remoto.web.sim.ProgressHub;
import br.remoto.web.sim.SimulationService;
import br.remoto.web.ui.ScenarioTexts;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.NoSuchElementException;

/** Execuções: enviar, acompanhar (SSE), cancelar, baixar resultados em CSV ou PNG. */
@Tag(name = "Runs", description = "Submitting simulations, following them, and downloading their results")
@RestController
@RequestMapping("/api/runs")
class RunController {

    /**
     * @param scenarioOrigin where the scenario of the run is now ({@link ScenarioSources#origin}),
     *                       for the link from the run back to it
     * @param queue          where the run stands while it waits, or {@code null}
     * @param displayName    the name to show for the run: that of its public scenario in the
     *                       language of the request, when it ran under that scenario's name
     *                       ({@link ScenarioTexts#runName}); {@code run.scenarioName} keeps the
     *                       name it ran under
     * @param scenarioId     the id its scenario has now, which is not that of {@code run} when the
     *                       public scenario was renamed after the run (issue #193)
     */
    record RunView(RunManifest run, Double progress, List<String> results, String scenarioOrigin,
                   SimulationService.QueuePlace queue, String displayName, String scenarioId) {
    }

    private final SimulationService simulations;
    private final RunRepository runs;
    private final ProgressHub progressHub;
    private final ScenarioSources sources;
    private final FigureRenderer figures;
    private final ScenarioTexts texts;
    private final NwbExport nwb;

    RunController(SimulationService simulations, RunRepository runs, ProgressHub progressHub,
                  ScenarioSources sources, FigureRenderer figures, ScenarioTexts texts, NwbExport nwb) {
        this.texts = texts;
        this.nwb = nwb;
        this.simulations = simulations;
        this.runs = runs;
        this.progressHub = progressHub;
        this.sources = sources;
        this.figures = figures;
    }

    @Operation(summary = "Submit a simulation",
            description = "Takes a scenario by id or inline. Answers 202 with the manifest of the new run and its address in Location. `without`"
                    + " lists the groups of outputs not to save: `force` (force, muscle, receptors and joint), `emg`,"
                    + " `membrane` (the signals of the marked neurons). What is saved is the same as in the complete run.")
    @PostMapping
    ResponseEntity<RunManifest> submit(Caller caller, @RequestBody ScenarioSources.RunRequest request) {
        RunManifest manifest = simulations.submit(caller.id(), caller.origin(), sources.resolve(caller, request),
                request.leftOut());
        return ResponseEntity.accepted().location(URI.create("/api/runs/" + manifest.runId())).body(manifest);
    }

    @Operation(summary = "List the runs of the area")
    @GetMapping
    List<RunView> list(Caller caller) {
        return runs.list(caller.id()).stream()
                .map(m -> new RunView(m, simulations.liveProgress(m.runId()).orElse(null), null, null,
                        simulations.queuePlace(caller.id(), m.runId()).orElse(null), texts.runName(m),
                        FormerScenarios.current(m.scenarioId())))
                .toList();
    }

    @Operation(summary = "One run: its manifest, its progress and the names of its results")
    @GetMapping("/{id}")
    RunView get(Caller caller, @PathVariable String id) {
        RunManifest m = find(caller, id);
        return new RunView(m, simulations.liveProgress(id).orElse(null), runs.resultNames(caller.id(), id),
                sources.origin(caller, m), simulations.queuePlace(caller.id(), id).orElse(null),
                texts.runName(m), FormerScenarios.current(m.scenarioId()));
    }

    @Operation(summary = "Follow a run as it goes (server-sent events)",
            description = "A stream of progress events that ends when the run does. Browsers read it with EventSource.")
    @GetMapping(path = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(Caller caller, @PathVariable String id) {
        find(caller, id);
        return progressHub.subscribe(id, () -> runs.find(caller.id(), id).map(RunManifest::status).orElse(RunStatus.FAILED));
    }

    @Operation(summary = "The scenario the run was submitted with")
    @GetMapping("/{id}/config")
    Scenario config(Caller caller, @PathVariable String id) {
        return runs.config(caller.id(), id).orElseThrow(() -> new NoSuchElementException(Messages.msg("run.notFound")));
    }

    /** Ativa: cancela (202). Terminada: apaga (204). */
    @Operation(summary = "Cancel a running simulation, or delete a finished one",
            description = "A run still going is cancelled (202); one already finished is deleted with its results (204).")
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(Caller caller, @PathVariable String id) {
        RunManifest m = find(caller, id);
        if (!m.status().isTerminal() && simulations.cancel(caller.id(), id)) {
            return ResponseEntity.accepted().build();
        }
        runs.delete(caller.id(), id);
        return ResponseEntity.noContent().build();
    }

    /** Execuções fixadas não são apagadas pela retenção automática. */
    @Operation(summary = "Pin or unpin a run",
            description = "The body is true or false. A pinned run is not removed by the automatic retention.")
    @PutMapping("/{id}/pinned")
    RunManifest pin(Caller caller, @PathVariable String id, @RequestBody boolean pinned) {
        RunManifest m = find(caller, id).withPinned(pinned);
        runs.save(caller.id(), m);
        return m;
    }

    @Operation(summary = "Download one result series as CSV")
    @GetMapping(path = "/{id}/results/{name}.csv", produces = "text/csv")
    ResponseEntity<Resource> csv(Caller caller, @PathVariable String id, @PathVariable String name) throws IOException {
        Path dir = resultsDir(caller, id, name);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(new InputStreamResource(ResultFiles.openCsv(dir, name)));
    }

    /** Figura para artigos e relatórios (JFreeChart, no servidor). */
    @Operation(summary = "One result series as a PNG figure",
            description = "Drawn on the server (JFreeChart), in the size and the lettering used for papers and reports.")
    @GetMapping(path = "/{id}/results/{name}.png", produces = MediaType.IMAGE_PNG_VALUE)
    byte[] png(Caller caller, @PathVariable String id, @PathVariable String name) {
        Path dir = resultsDir(caller, id, name);
        return figures.png(name, series(dir, name, 20_000), name.startsWith("disparos-"));
    }

    record Preview(String header, int totalPoints, double[] x, double[] y) {
    }

    /**
     * Prévia reduzida para gráficos no navegador: execuções do motor original podem ter
     * centenas de milhares de pontos por série; o CSV completo continua disponível.
     */
    @Operation(summary = "A reduced preview of one result series, for charts in the browser",
            description = "At most max points (100 to 50000, 5000 by default); the CSV keeps every point.")
    @GetMapping("/{id}/results/{name}/preview")
    Preview preview(Caller caller, @PathVariable String id, @PathVariable String name,
                    @org.springframework.web.bind.annotation.RequestParam(defaultValue = "5000") int max) {
        Path dir = resultsDir(caller, id, name);
        ResultFiles.Columns reduced = series(dir, name, Math.max(100, Math.min(max, 50_000)));
        return new Preview(reduced.header(), reduced.totalPoints(), reduced.x(), reduced.y());
    }

    /**
     * A result of two numeric columns. The tables and the signals of single neurons have more
     * columns, and asking their figure or preview answered 400 with the message of the Java parser
     * ("For input string: ...", issue #72, details); it now says what the result is not and where
     * its CSV is.
     */
    private static ResultFiles.Columns series(Path dir, String name, int maxPoints) {
        try {
            return ResultFiles.read(dir, name, maxPoints);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Messages.msg("run.notASeries", name));
        }
    }

    /** Traz de volta uma execução exportada (.zip), com um id novo, para ver os resultados de novo. */
    @Operation(summary = "Import a run from a .zip",
            description = "Takes the .zip of export.zip (results as results/*.csv) and the folder of remoto run "
                    + "zipped as it is (results as results/*.csv.gz), at the top of the .zip or inside folders; "
                    + "a .zip with more than one run is refused. The run comes back with a new id, so importing "
                    + "it twice gives two runs.")
    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<RunManifest> importZip(Caller caller, @RequestParam("file") MultipartFile file) throws IOException {
        try (var in = file.getInputStream()) {
            RunManifest m = runs.importZip(caller.id(), in);
            return ResponseEntity.created(URI.create("/api/runs/" + m.runId())).body(m);
        }
    }

    /** A execução inteira num .zip: manifesto, configuração e todos os resultados em CSV. */
    @Operation(summary = "Download the whole run as a .zip",
            description = "The manifest, the scenario it ran and every result in CSV.")
    @GetMapping(path = "/{id}/export.zip", produces = "application/zip")
    ResponseEntity<StreamingResponseBody> exportZip(Caller caller, @PathVariable String id) {
        RunManifest m = find(caller, id);
        StreamingResponseBody body = out -> runs.exportZip(caller.id(), m.runId(), out);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ScenarioController.attachment("remoto-" + m.runId() + ".zip"))
                .body(body);
    }

    /**
     * The run as a Neurodata Without Borders file, made by the Python package of the repository
     * when the server has it ({@link NwbExport}); the first download of a run waits for the file
     * to be made.
     */
    @Operation(summary = "Download a finished run as a Neurodata Without Borders (NWB) file",
            description = "Only on servers with Python and pyremoto (remoto.python.command); 404 elsewhere. "
                    + "The first request of a run makes the file, which can take minutes for a long run.")
    @GetMapping(path = "/{id}/export.nwb", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    ResponseEntity<Resource> exportNwb(Caller caller, @PathVariable String id) throws InterruptedException {
        RunManifest m = find(caller, id);
        if (!nwb.available()) {
            throw problem(HttpStatus.NOT_FOUND, Messages.msg("run.nwb.off"));
        }
        if (m.status() != RunStatus.DONE) {
            throw problem(HttpStatus.CONFLICT, Messages.msg("run.nwb.notDone"));
        }
        Path file;
        try {
            file = nwb.file(caller.id(), m.runId());
        } catch (java.io.IOException e) {
            throw problem(HttpStatus.INTERNAL_SERVER_ERROR, Messages.msg("run.nwb.failed", e.getMessage()));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ScenarioController.attachment("remoto-" + m.runId() + ".nwb"))
                .body(new FileSystemResource(file));
    }

    private static ErrorResponseException problem(HttpStatus status, String detail) {
        return new ErrorResponseException(status, ProblemDetail.forStatusAndDetail(status, detail), null);
    }

    private RunManifest find(Caller caller, String id) {
        return runs.find(caller.id(), id).orElseThrow(() -> new NoSuchElementException(Messages.msg("run.notFound")));
    }

    /** Só aceita nomes que existem de fato na execução do próprio usuário. */
    private Path resultsDir(Caller caller, String id, String name) {
        RunManifest m = find(caller, id);
        if (!runs.resultNames(caller.id(), id).contains(name)) {
            throw new NoSuchElementException(LeftOut.message(m.leftOut(), name)
                    .orElseGet(() -> Messages.msg("result.notFound")));
        }
        return runs.resultsDir(caller.id(), id);
    }
}
