package br.remoto.web.sim;

import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.SampleStats;
import br.remoto.core.protocol.Sweep;
import br.remoto.storage.UserId;
import br.remoto.storage.run.ResultFiles;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.storage.run.RunStatus;
import br.remoto.web.i18n.Messages;
import br.remoto.web.results.LeftOut;
import br.remoto.web.results.ResultCatalog;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * The summary of a batch of repetitions (issue #76): per measure, the number of runs, the mean, the
 * standard deviation, the standard error and the 95% confidence interval of the mean, with the
 * code of {@code remoto sweep --seeds} ({@link SampleStats}, {@link Sweep#evaluate}), so that the
 * same scenario, seeds and measure give the same numbers in both.
 *
 * <p>The measures are read from the stored outputs of the finished runs, after they ran, and can be
 * chosen and changed on the page without running anything again. The stored numbers are those the
 * engine gave ({@code Double.toString} keeps every bit), so a measure here is the measure of the
 * command line. A run that did not finish (failed, cancelled, still waiting) gives no sample, and the
 * {@code n} of the summary says how many did.
 */
@Component
public class BatchSummary {

    /** No reduction when reading a stored output (half the largest int, so the stride sum does not overflow). */
    private static final int ALL_POINTS = Integer.MAX_VALUE / 2;

    private final RunRepository runs;

    public BatchSummary(RunRepository runs) {
        this.runs = runs;
    }

    /** One run of the batch and the value of each measure in it (NaN for none, or not finished). */
    public record RunValues(RunManifest run, double[] values) {
    }

    /**
     * One line of the summary: the measure as it was written, its unit and the summary of its samples.
     *
     * @param unit the unit of the measure ("N", "N·m", "Hz", "%"), "1" for a ratio without unit
     *             (cv, isicv, cv2), the word for a count; null when no finished run says it
     */
    public record Line(String measure, String unit, SampleStats stats) {
    }

    /**
     * The summary of a batch.
     *
     * @param measures the measures, as they were written, in order
     * @param runs     the runs, in the order of their seeds
     * @param lines    one per measure
     * @param finished how many runs finished and were measured
     */
    public record Summary(String batchId, List<String> measures, List<RunValues> runs, List<Line> lines,
                          int finished) {

        /** Whether some run of the batch is still waiting or running. */
        public boolean pending() {
            return runs.stream().anyMatch(r -> !r.run().status().isTerminal());
        }

        /** The first run, which carries the scenario of the batch (all its runs share it but the seed). */
        public RunManifest first() {
            return runs.get(0).run();
        }
    }

    /** The runs of a batch of this area, in the order of their seeds; empty when there is no such batch. */
    public List<RunManifest> runsOf(UserId owner, String batchId) {
        return runs.list(owner).stream()
                .filter(m -> batchId.equals(m.batchId()))
                .sorted(Comparator.comparingLong(RunManifest::seed))
                .toList();
    }

    /**
     * The measures the page proposes when none were given: the mean force of each muscle and the
     * median discharge rate of the units of each nucleus over the whole run, as far as the first
     * finished run has those outputs. Empty while no run finished.
     *
     * <p>A rate needs a unit that fires twice. In a reflex (H, M, F waves) each unit fires once, and
     * the rate had no value in any run (n = 0, 11/12/2026): there, the number of spikes of the
     * nucleus is proposed instead, decided on the first finished run.
     */
    public List<String> defaultMeasures(UserId owner, List<RunManifest> batch) {
        RunManifest done = batch.stream().filter(m -> m.status() == RunStatus.DONE).findFirst().orElse(null);
        if (done == null) {
            return List.of();
        }
        List<String> names = runs.resultNames(owner, done.runId()).stream().sorted().toList();
        List<String> measures = new ArrayList<>();
        for (String name : names) {
            if (name.startsWith("forca-") && name.indexOf('-', "forca-".length()) < 0) {
                measures.add("mean(" + name + ")");
            }
        }
        if (names.contains("torque")) {
            measures.add("mean(torque)");
        }
        for (String name : names) {
            if (name.startsWith("disparos-") && name.indexOf('-', "disparos-".length()) < 0) {
                String rate = "rate(" + name + ")";
                boolean hasRate = !Double.isNaN(measure(owner, done, List.of(Measure.parse(rate)))[0]);
                measures.add(hasRate ? rate : "count(" + name + ")");
            }
        }
        return measures;
    }

    /**
     * The summary of the batch for these measures (each in the text of {@code remoto sweep
     * --measure}).
     *
     * @throws NoSuchElementException   when the area has no batch with this id
     * @throws IllegalArgumentException when a measure cannot be read, or needs what a page cannot give
     */
    public Summary summarize(UserId owner, String batchId, List<String> texts) {
        List<RunManifest> batch = runsOf(owner, batchId);
        if (batch.isEmpty()) {
            throw new NoSuchElementException(Messages.msg("batch.notFound"));
        }
        List<String> written = new ArrayList<>(new LinkedHashSet<>(texts.stream()
                .map(String::trim).filter(t -> !t.isEmpty()).toList()));
        List<Measure> measures = new ArrayList<>();
        for (String text : written) {
            Measure m;
            try {
                m = Measure.parse(text);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(Messages.msg("batch.badMeasure", text, e.getMessage()));
            }
            if (m.needsReference()) {
                throw new IllegalArgumentException(Messages.msg("batch.coverage", text));
            }
            measures.add(m);
        }
        List<RunValues> values = new ArrayList<>();
        int finished = 0;
        for (RunManifest run : batch) {
            double[] v = new double[measures.size()];
            java.util.Arrays.fill(v, Double.NaN);
            if (run.status() == RunStatus.DONE && !measures.isEmpty()) {
                v = measure(owner, run, measures);
                finished++;
            } else if (run.status() == RunStatus.DONE) {
                finished++;
            }
            values.add(new RunValues(run, v));
        }
        ResultCatalog catalog = catalog(owner, batch);
        List<Line> lines = new ArrayList<>();
        for (int k = 0; k < measures.size(); k++) {
            double[] samples = new double[values.size()];
            for (int r = 0; r < samples.length; r++) {
                samples[r] = values.get(r).values()[k];
            }
            lines.add(new Line(measures.get(k).name(), unitOf(measures.get(k), catalog), SampleStats.of(samples)));
        }
        return new Summary(batchId, written, values, lines, finished);
    }

    /**
     * The catalog of results of the first finished run of the batch: the outputs a measure can read,
     * with what each is and its unit (all the runs of a batch share the scenario, and so the outputs).
     * Null while no run finished.
     */
    public ResultCatalog catalog(UserId owner, List<RunManifest> batch) {
        return batch.stream().filter(m -> m.status() == RunStatus.DONE).findFirst()
                .map(m -> ResultCatalog.read(runs.resultsDir(owner, m.runId()), runs.resultNames(owner, m.runId())))
                .orElse(null);
    }

    /**
     * The unit of a measure: that of its output for a value of a series (mean, sd, max, min, p2p),
     * none for a ratio (cv, isicv, cv2, coherence), ms for the latency and the duration of a response, that of its
     * output for its amplitude and that unit times ms for its area (issue #120), Hz for a
     * discharge rate, % for a coverage, and the thing
     * counted for count and units. The unit of an output is the one the run wrote in its catalog of
     * results, as the charts show it; null while no run finished, or when the catalog has no unit.
     */
    public static String unitOf(Measure m, ResultCatalog catalog) {
        Measure.Function f = m.function();
        if (f.summary() == Measure.Summary.COVERAGE) {
            return "%";
        }
        if (f.quantity() != null) {
            return f.quantity() == br.remoto.core.protocol.DischargeStatistics.Quantity.RATE ? "Hz" : "1";
        }
        if (f == Measure.Function.COUNT) {
            return Messages.msg("batch.unit.spikes");
        }
        if (f == Measure.Function.UNITS) {
            return Messages.msg("batch.unit.units");
        }
        if (f == Measure.Function.CV || f == Measure.Function.COHERENCE) {
            return "1";
        }
        if (f == Measure.Function.LATENCY || f == Measure.Function.DURATION) {
            return "ms";
        }
        if (catalog == null) {
            return null;
        }
        String unit = catalog.entry(m.output()).map(ResultCatalog.Entry::unit).filter(u -> !u.isBlank())
                .map(u -> u.replaceAll("(?<=\\p{L})\\.(?=\\p{L})", "·")).orElse(null); // N.m is N·m
        return f == Measure.Function.AREA && unit != null ? unit + "·ms" : unit;
    }

    private double[] measure(UserId owner, RunManifest run, List<Measure> measures) {
        Path dir = runs.resultsDir(owner, run.runId());
        Set<String> stored = Set.copyOf(runs.resultNames(owner, run.runId()));
        Map<String, double[][]> series = new HashMap<>();
        Map<String, Object[]> spikes = new HashMap<>();
        for (Measure m : measures) {
            for (String name : m.outputs()) {
                if (!stored.contains(name)) {
                    if (!m.function().spikes()) {
                        throw new IllegalArgumentException(LeftOut.message(run.leftOut(), name)
                                .orElseGet(() -> Messages.msg("batch.noOutput", m.name(), name)));
                    }
                    continue; // a train that is not there has no spikes, as in the sweep
                }
                if (series.containsKey(name) || spikes.containsKey(name)) {
                    continue;
                }
                ResultFiles.Columns c = ResultFiles.read(dir, name, ALL_POINTS);
                if (m.function().spikes()) {
                    int[] units = new int[c.y().length];
                    for (int i = 0; i < units.length; i++) {
                        units[i] = (int) c.y()[i];
                    }
                    spikes.put(name, new Object[] {units, c.x()});
                } else {
                    series.put(name, new double[][] {c.x(), c.y()});
                }
            }
        }
        return Sweep.evaluate(measures, series, spikes);
    }

    /**
     * The summary in CSV, as {@code sweep-summary.csv} without the column of the parameter: one line
     * per measure. It opens with a provenance block in comment lines ({@code #}, which pandas and R
     * skip): the scenario, the engine and each run with its seed and the hash of its scenario.
     */
    public static String csv(Summary s) {
        StringBuilder out = new StringBuilder(provenance(s));
        out.append(SampleStats.HEADER).append('\n');
        for (Line line : s.lines()) {
            out.append(SampleStats.csv(line.measure())).append(',').append(line.stats().cells()).append('\n');
        }
        return out.toString();
    }

    /** The value of each measure in each run, as {@code sweep.csv} of a sweep with seeds, without the parameter. */
    public static String runsCsv(Summary s) {
        StringBuilder out = new StringBuilder(provenance(s));
        out.append("seed,run");
        s.measures().forEach(m -> out.append(',').append(SampleStats.csv(m)));
        out.append(",status\n");
        for (RunValues r : s.runs()) {
            out.append(r.run().seed()).append(',').append(r.run().runId());
            for (double v : r.values()) {
                out.append(',').append(SampleStats.number(v));
            }
            out.append(',').append(r.run().status()).append('\n');
        }
        return out.toString();
    }

    private static String provenance(Summary s) {
        RunManifest first = s.first();
        StringBuilder sb = new StringBuilder("# ReMoto 4 — batch of repetitions\n");
        sb.append("# batch: ").append(s.batchId()).append('\n');
        sb.append("# scenario: ").append(first.scenarioId()).append('\n');
        sb.append("# scenario name: ").append(first.scenarioName()).append('\n');
        sb.append("# engine version: ").append(first.engineVersion()).append('\n');
        if (!first.leftOut().isEmpty()) {
            sb.append("# not saved by the runs: ").append(String.join(", ", first.leftOut())).append('\n');
        }
        sb.append("# seeds: the seed of the scenario plus 0 to ").append(s.runs().size() - 1)
                .append(", as remoto sweep --seeds ").append(s.runs().size()).append('\n');
        for (Line line : s.lines()) {
            if (line.unit() != null) {
                sb.append("# unit of ").append(line.measure()).append(": ").append(line.unit()).append('\n');
            }
        }
        sb.append("# runs measured: ").append(s.finished()).append(" of ").append(s.runs().size()).append('\n');
        sb.append("# summary: mean, sd with n - 1, se = sd / sqrt(n), 95% CI of the mean with Student's t;"
                + " each run an independent sample\n");
        for (RunValues r : s.runs()) {
            sb.append("# run ").append(r.run().runId()).append(": seed ").append(r.run().seed())
                    .append(", ").append(r.run().status()).append(", scenario sha256 ")
                    .append(r.run().scenarioSha256()).append('\n');
        }
        return sb.toString();
    }
}
