package br.remoto.web.api;

import br.remoto.core.protocol.SampleStats;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.RunManifest;
import br.remoto.web.i18n.Messages;
import br.remoto.web.security.Caller;
import br.remoto.web.sim.BatchSummary;
import br.remoto.web.sim.SimulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Batches of repetitions (issue #76): one scenario run with several seeds, the rule of
 * {@code remoto sweep --seeds}, and the summary of chosen measures across the runs. Each run of a
 * batch is an ordinary run of {@code /api/runs}, with the id of its batch in the manifest.
 */
@Tag(name = "Batches", description = "Running a scenario with several seeds, and the summary across the runs")
@RestController
@RequestMapping("/api/batches")
class BatchController {

    /**
     * What a batch asks for: the scenario as in {@code POST /api/runs} (inline, by id, or public)
     * and how many runs, and the groups of outputs that none of them saves ({@code without}, as there).
     */
    record BatchRequest(Scenario scenario, String scenarioId, String publicScenarioId, Integer repetitions,
                        List<String> without) {
    }

    /** A batch: its id and its runs, in the order of their seeds. */
    record BatchView(String batchId, List<RunManifest> runs) {
    }

    /** One line of the summary; a number that does not exist (one run, or none) is null. */
    record LineView(String measure, String unit, int n, Double mean, Double sd, Double se, Double ci95Low,
                    Double ci95High) {

        static LineView of(BatchSummary.Line line) {
            SampleStats s = line.stats();
            return new LineView(line.measure(), line.unit(), s.n(), num(s.mean()), num(s.sd()), num(s.se()), num(s.low()),
                    num(s.high()));
        }
    }

    /** One run and the value of each measure in it (null for none). */
    record RunValuesView(String runId, long seed, String status, List<Double> values) {
    }

    /**
     * The summary of a batch.
     *
     * @param pending  whether some run still waits or runs: the summary will change
     * @param finished how many runs finished and were measured
     */
    record SummaryView(String batchId, List<String> measures, List<LineView> summary, List<RunValuesView> runs,
                       int finished, boolean pending) {
    }

    private final SimulationService simulations;
    private final ScenarioSources sources;
    private final BatchSummary batches;

    BatchController(SimulationService simulations, ScenarioSources sources, BatchSummary batches) {
        this.simulations = simulations;
        this.sources = sources;
        this.batches = batches;
    }

    @Operation(summary = "Submit a batch of repetitions",
            description = "Runs the scenario `repetitions` times, with the seed of the scenario plus 0, 1, ...,"
                    + " repetitions - 1, as `remoto sweep --seeds`. Each run waits in the queue like any other;"
                    + " the batch goes in whole or not at all. `without` is that of POST /api/runs. Answers 202 with the batch and its address in Location.")
    @PostMapping
    ResponseEntity<BatchView> submit(Caller caller, @RequestBody BatchRequest request) {
        if (request.repetitions() == null) {
            throw new IllegalArgumentException(Messages.msg("batch.repetitions", "?", "—"));
        }
        ScenarioSources.RunRequest each = new ScenarioSources.RunRequest(request.scenario(), request.scenarioId(),
                request.publicScenarioId(), request.without());
        List<RunManifest> runs = simulations.submitBatch(caller.id(), caller.origin(), sources.resolve(caller, each),
                request.repetitions(), each.leftOut());
        String batchId = runs.get(0).batchId();
        return ResponseEntity.accepted().location(URI.create("/api/batches/" + batchId))
                .body(new BatchView(batchId, runs));
    }

    @Operation(summary = "One batch: its runs, in the order of their seeds")
    @GetMapping("/{id}")
    BatchView get(Caller caller, @PathVariable String id) {
        List<RunManifest> runs = batches.runsOf(caller.id(), id);
        if (runs.isEmpty()) {
            throw new NoSuchElementException(Messages.msg("batch.notFound"));
        }
        return new BatchView(id, runs);
    }

    @Operation(summary = "The summary of a batch",
            description = "Per measure: n, mean, standard deviation, standard error and the 95% confidence interval"
                    + " of the mean (Student's t), over the finished runs, with the code of `remoto sweep --seeds`."
                    + " Without `measure`, the mean force of each muscle and the median discharge rate of each nucleus.")
    @GetMapping("/{id}/summary")
    SummaryView summary(Caller caller, @PathVariable String id,
                        @Parameter(description = "A measure in the text of `remoto sweep --measure`, e.g."
                                + " mean(forca-SOL,1000,5000); repeat for several")
                        @RequestParam(name = "measure", required = false) List<String> measure) {
        BatchSummary.Summary s = summarize(caller, id, measure);
        List<RunValuesView> runs = new ArrayList<>();
        for (BatchSummary.RunValues r : s.runs()) {
            List<Double> values = new ArrayList<>();
            for (double v : r.values()) {
                values.add(num(v));
            }
            runs.add(new RunValuesView(r.run().runId(), r.run().seed(), r.run().status().name(), values));
        }
        return new SummaryView(id, s.measures(), s.lines().stream().map(LineView::of).toList(), runs,
                s.finished(), s.pending());
    }

    @Operation(summary = "The summary of a batch in CSV",
            description = "As sweep-summary.csv without the column of the parameter, after a provenance block in"
                    + " comment lines (#).")
    @GetMapping(path = "/{id}/summary.csv", produces = "text/csv")
    ResponseEntity<byte[]> summaryCsv(Caller caller, @PathVariable String id,
                                      @RequestParam(name = "measure", required = false) List<String> measure) {
        return csvFile("batch-" + id + "-summary.csv", BatchSummary.csv(summarize(caller, id, measure)));
    }

    @Operation(summary = "The value of each measure in each run of a batch, in CSV")
    @GetMapping(path = "/{id}/runs.csv", produces = "text/csv")
    ResponseEntity<byte[]> runsCsv(Caller caller, @PathVariable String id,
                                   @RequestParam(name = "measure", required = false) List<String> measure) {
        return csvFile("batch-" + id + "-runs.csv", BatchSummary.runsCsv(summarize(caller, id, measure)));
    }

    private BatchSummary.Summary summarize(Caller caller, String id, List<String> measure) {
        List<String> measures = measure == null || measure.stream().allMatch(String::isBlank)
                ? batches.defaultMeasures(caller.id(), batches.runsOf(caller.id(), id)) : measure;
        return batches.summarize(caller.id(), id, measures);
    }

    private static ResponseEntity<byte[]> csvFile(String name, String text) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .body(text.getBytes(StandardCharsets.UTF_8));
    }

    private static Double num(double v) {
        return Double.isNaN(v) ? null : v;
    }
}
