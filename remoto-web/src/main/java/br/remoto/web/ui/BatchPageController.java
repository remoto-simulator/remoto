package br.remoto.web.ui;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.SampleStats;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.web.i18n.Messages;
import br.remoto.web.results.LeftOut;
import br.remoto.web.results.ResultCatalog;
import br.remoto.web.results.ResultLabels;
import br.remoto.web.security.Caller;
import br.remoto.web.sim.BatchSummary;
import br.remoto.web.sim.InvalidScenarioException;
import br.remoto.web.sim.QuotaExceededException;
import br.remoto.web.sim.SimulationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * The page of a batch of repetitions (issue #76): its runs, the measures chosen and their summary
 * across the runs, and the CSV files. And the way into a batch from a run on the results screen:
 * "Several seeds" runs the configuration of that run with N seeds.
 */
@Controller
class BatchPageController {

    /** How long the page waits before it shows again the runs still waiting or running, in seconds. */
    static final int REFRESH_S = 5;

    private final BatchSummary batches;
    private final SimulationService simulations;
    private final RunRepository runs;
    private final ScenarioTexts texts;

    BatchPageController(BatchSummary batches, SimulationService simulations, RunRepository runs, ScenarioTexts texts) {
        this.batches = batches;
        this.simulations = simulations;
        this.runs = runs;
        this.texts = texts;
    }

    /** One line of the summary, the numbers as the page shows them (six significant digits, as the CSV). */
    record LineRow(String measure, String what, String unit, int n, String mean, String sd, String se, String low, String high) {
    }

    /**
     * One output a measure can read, as the list of the available ones shows it.
     *
     * @param name      the name of the output, as a measure writes it (forca-SOL)
     * @param what      what it is, in the language of the page (Força do músculo · SOL)
     * @param unit      its unit, or empty for a spike train
     * @param functions the functions that apply to it
     */
    record OutputRow(String name, String what, String unit, String functions) {
    }

    /** The functions of a measure on a series, and on a spike train (Measure.Function). */
    private static final String SERIES_FUNCTIONS = "mean, sd, cv, max, min, p2p, latency, duration, amp, area";
    private static final String SPIKE_FUNCTIONS = "count, units, rate, isicv, cv2, coherence";

    /** One run of the batch, with the value of each measure. */
    record RunRow(String runId, long seed, String status, List<String> values) {
    }

    /**
     * @param measures the measures, one per line, as the form sends them (a textarea), or empty for
     *                 the ones the page proposes
     */
    @GetMapping("/batches/{id}")
    String page(Caller caller, @PathVariable String id, @RequestParam(name = "measures", required = false) String measures,
                Model model, HttpServletResponse response) {
        List<RunManifest> batch = batches.runsOf(caller.id(), id);
        if (batch.isEmpty()) {
            throw new NoSuchElementException(Messages.msg("batch.notFound"));
        }
        List<String> chosen = measures == null || measures.isBlank()
                ? batches.defaultMeasures(caller.id(), batch)
                : Arrays.stream(measures.split("\\R")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        BatchSummary.Summary summary;
        try {
            summary = batches.summarize(caller.id(), id, chosen);
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            summary = batches.summarize(caller.id(), id, List.of());
        }
        model.addAttribute("batchId", id);
        model.addAttribute("scenarioName", texts.runName(batch.get(0)));
        model.addAttribute("scenarioId", batch.get(0).scenarioId());
        model.addAttribute("engineVersion", batch.get(0).engineVersion());
        model.addAttribute("notSaved", LeftOut.names(batch.get(0).leftOut()));
        model.addAttribute("firstSeed", String.valueOf(batch.get(0).seed())); // no grouping of digits
        model.addAttribute("lastSeed", String.valueOf(batch.get(batch.size() - 1).seed()));
        model.addAttribute("total", batch.size());
        model.addAttribute("finished", summary.finished());
        model.addAttribute("pending", summary.pending());
        model.addAttribute("refreshS", REFRESH_S);
        model.addAttribute("measuresText", String.join("\n", chosen));
        model.addAttribute("measures", summary.measures());
        // the sign of the torque is a convention of the model, and the page did not say it (11/12/2026)
        model.addAttribute("torqueNote", summary.lines().stream()
                .anyMatch(l -> "torque".equals(Measure.parse(l.measure()).output())));
        model.addAttribute("units", summary.lines().stream().map(l -> unitShown(l.unit())).toList());
        ResultCatalog catalog = batches.catalog(caller.id(), batch);
        model.addAttribute("outputs", catalog == null ? List.of() : catalog.entries().stream()
                .filter(e -> "serie".equals(e.kind()) || "disparos".equals(e.kind()))
                .map(e -> new OutputRow(e.name(), what(e), "serie".equals(e.kind()) ? unitShown(dotted(e.unit())) : "",
                        "serie".equals(e.kind()) ? SERIES_FUNCTIONS : SPIKE_FUNCTIONS))
                .toList());
        model.addAttribute("lines", summary.lines().stream().map(l -> {
            SampleStats s = l.stats();
            String output = Measure.parse(l.measure()).output();
            String what = catalog == null ? "" : catalog.entry(output).map(BatchPageController::what).orElse("");
            return new LineRow(l.measure(), what, unitShown(l.unit()), s.n(), shown(s.mean()), shown(s.sd()), shown(s.se()), shown(s.low()),
                    shown(s.high()));
        }).toList());
        model.addAttribute("runRows", summary.runs().stream().map(r -> new RunRow(r.run().runId(), r.run().seed(),
                r.run().status().name(), Arrays.stream(r.values()).mapToObj(BatchPageController::shown).toList()))
                .toList());
        UriComponentsBuilder query = UriComponentsBuilder.newInstance();
        summary.measures().forEach(m -> query.queryParam("measure", m));
        String q = query.encode().build().toUriString();
        model.addAttribute("summaryCsv", "/api/batches/" + id + "/summary.csv" + q);
        model.addAttribute("runsCsv", "/api/batches/" + id + "/runs.csv" + q);
        response.setHeader("Cache-Control", "no-store");
        return "lote";
    }

    /**
     * What an output is, in the language of the page: the label the run wrote in its catalog
     * ("Muscle force"), translated as on the results screen, and the muscle or nucleus when the label
     * does not say it. The name of the output stays as it is (forca-SOL): it is the name of its file
     * and what a measure, the command line and a script write, in any language.
     */
    static String what(ResultCatalog.Entry e) {
        String label = ResultLabels.translate(e.label());
        String nucleus = e.nucleus() == null ? "" : e.nucleus();
        return nucleus.isEmpty() || label.contains(nucleus) ? label : label + " · " + nucleus;
    }

    /** N.m as N·m. */
    private static String dotted(String unit) {
        return unit == null || unit.isBlank() ? null : unit.replaceAll("(?<=\\p{L})\\.(?=\\p{L})", "·");
    }

    /** The unit as the page writes it: a ratio without unit ("1") in words, none as empty. */
    private static String unitShown(String unit) {
        return unit == null ? "" : "1".equals(unit) ? Messages.msg("batch.unit.none") : unit;
    }

    /**
     * "Several seeds" on the results screen: the configuration of a run, seed included, run
     * {@code repetitions} times with that seed plus 0 to {@code repetitions - 1}, saving what the boxes
     * say, or what the run saved when the request has none ({@link SavedOutputs}). Answers with the
     * address of the page of the new batch in {@code HX-Redirect}, or 400 with the reason.
     */
    @PostMapping("/ui/runs/{id}/batch")
    ResponseEntity<String> fromRun(Caller caller, @PathVariable String id, @RequestParam int repetitions,
                                   @RequestParam(defaultValue = "false") boolean choice,
                                   @RequestParam(required = false) List<String> saved,
                                   HttpServletRequest request) {
        try {
            Scenario scenario = runs.config(caller.id(), id)
                    .orElseThrow(() -> new NoSuchElementException(Messages.msg("run.notFound")));
            Set<OutputGroup> ofTheRun = runs.find(caller.id(), id).map(m -> OutputGroup.parse(m.leftOut())).orElse(Set.of());
            List<RunManifest> batch = simulations.submitBatch(caller.id(), caller.origin(), scenario, repetitions,
                    SavedOutputs.leftOut(choice, saved, ofTheRun));
            return ResponseEntity.ok().header("HX-Redirect",
                    request.getContextPath() + "/batches/" + batch.get(0).batchId()).body("");
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.TEXT_PLAIN).body(e.getMessage());
        } catch (QuotaExceededException | InvalidScenarioException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
                    .body(e.getMessage());
        }
    }

    /** A number of the page: six significant digits, as the CSV; a dash where there is no number. */
    static String shown(double v) {
        return Double.isNaN(v) ? "—" : SampleStats.number(v);
    }
}
