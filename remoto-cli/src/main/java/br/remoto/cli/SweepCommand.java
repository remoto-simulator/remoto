package br.remoto.cli;

import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.model.ModelStoppedException;
import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.Protocols;
import br.remoto.core.protocol.ScenarioParameter;
import br.remoto.core.protocol.Sweep;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.Hashing;
import br.remoto.storage.Ids;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.StorageFiles;
import br.remoto.storage.run.CsvGzResultSink;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@code remoto sweep scenario.json ...}: a batch protocol, the same scenario run for each value
 * of a parameter, with a table of the measures of each simulation (sweep.csv).
 *
 * <p>With {@code --seeds N} each value runs with N seeds, the seed of the scenario plus 0 to N - 1,
 * so that the first repetition is the run without the option; sweep.csv gets the seed of each run,
 * and {@link SweepSummary} writes the mean and the confidence interval of each measure (issue #50).
 * Without the option the files are those of before, byte for byte.
 *
 * <p>With {@code --design FILE.csv} the batch is a table with one row per simulation and one column
 * per parameter, and a column of seeds ({@link DesignFile}, issue #121): each row runs as the
 * scenario with those parameters and that seed would run alone, and sweep.csv has its parameters as
 * the file writes them, its seed, its engine and its measures. With {@code --keep-runs}, the folder
 * of each row is that of {@code remoto run}, manifest included.
 *
 * <p>With {@code --parallel P} up to P runs go at once ({@link ParallelRuns}, issue #77), each with
 * the cores divided among them unless {@code --threads} says otherwise; the files are those of the
 * runs one after another, byte for byte, since run k still goes to row k and to {@code run-k/}.
 * Without the option nothing changes.
 */
@Command(name = "sweep",
        description = {"Runs the scenario once for each value of a parameter and writes the measures of each"
                + " simulation in sweep.csv.",
                "Ready protocols: --protocol hm (recruitment curve of the H reflex and the M wave, varying the"
                        + " intensity of the nerve stimulus), --protocol ct (conditioning of the H reflex, varying"
                        + " the conditioning-test interval between the pulse on one nerve and that on another) and"
                        + " --protocol force (force variability, varying the mean interval of a descending tract; in"
                        + " a tract set by a constant signal, the interval replaces the signal).",
                "Or any batch: --param and --measure (see below).",
                "Or a design, with several parameters per simulation: --design and --measure, one row of the design"
                        + " per simulation.",
                "One simulation is one sample: in a scenario with random input (tracts, afferents, noise), another"
                        + " seed gives another number. With --seeds N each value runs with N seeds, and"
                        + " sweep-summary.csv has the mean, the standard deviation, the standard error and the 95%%"
                        + " confidence interval of each measure."},
        sortOptions = false)
final class SweepCommand implements Callable<Integer> {

    @Parameters(index = "0", description = "JSON file of the scenario")
    Path scenarioFile;

    @Option(names = "--protocol", description = "hm, ct or force")
    String protocol;

    @Option(names = "--param", description = "the parameter that varies: TABLE:KEY=VALUE[,KEY=VALUE]:COLUMN"
            + " (e.g. NERVE:CD_NERVE=PTN:PEAK), settings.path (e.g. settings.nerveStimulus.PTN.pulseWidth),"
            + " seed or durationMs")
    String param;

    @Option(names = "--measure", description = "a measure of each simulation: [name=]function(output[,from,to]),"
            + " with the window in ms; functions p2p, max, min, mean, sd, cv (series), latency and duration (latency"
            + " and duration of an evoked response in the window, in ms), amp and area (from the baseline to the peak"
            + " of the first phase of the response, and the area of that phase, in the unit of the series and in it"
            + " times ms; for these four, the fourth argument is the time of the stimulus, and without it the"
            + " stimulus is the start of the window), count, units (spikes) and,"
            + " unit by unit, rate (mean firing rate, Hz), isicv (CV of the intervals between spikes)"
            + " and cv2 (CV2 of the intervals): the name alone is the median across the units; with _mean and _sd,"
            + " the mean and the standard deviation across them; with _coverage, the geometric coverage (%%) of a"
            + " reference distribution (--reference). These three take a fourth argument, the longest interval that"
            + " counts, in ms (above it is a pause); only a unit with three intervals or more is counted."
            + " And coherence(spikes,from,to,Hz,Hz[,units]), the mean coherence, from one frequency to another,"
            + " between the cumulative trains of two groups of units, each with the number of units of the last"
            + " argument (without it, half of the active ones): both of the same train, or one of each with the two"
            + " joined by + (disparos-SOL+disparos-MG); the window has 2 s or more."
            + " E.g. M=p2p(emg-SOL,7,25), cv2(disparos-SOL,2000,5000,300), coherence(disparos-TA,2000,32000,1,5,12)."
            + " Can be repeated.")
    List<String> measures = new ArrayList<>();

    @Option(names = "--reference", paramLabel = "QUANTITY=FILE[:COLUMN]",
            description = "the reference distribution of the _coverage measures: the values of rate, isicv or cv2 of"
                    + " recorded units, one per line of a column of a CSV (the column by the name in the header or"
                    + " by its number, from 1; without it, the only one or the one with the name of the quantity)."
                    + " The name of a measure can go in place of the quantity. E.g."
                    + " --reference rate=recordings.csv:rate. Can be repeated.")
    List<String> references = new ArrayList<>();

    @Option(names = "--values", split = ",", description = "the values of the parameter, separated by commas")
    List<Double> values;

    @Option(names = "--range", description = "the values from FROM to TO in steps of STEP: FROM:TO:STEP (e.g. 5:40:1)")
    String range;

    @Option(names = "--design", paramLabel = "FILE.csv",
            description = "a design: a CSV with one row per simulation and one column per parameter, with the address of"
                    + " --param in the header (in quotes when it has commas), and the column seed, optional, with the"
                    + " seed of each row. Each row runs as the scenario with those parameters and that seed would run"
                    + " alone; sweep.csv has the parameters as the design writes them, the seed, the engine"
                    + " (engineVersion) and the measures, in the order of the design, and with --keep-runs the"
                    + " run-k/ of each row has manifest.json and config.json, as the folder of run. The decimal mark"
                    + " is the point. Not to be used with --protocol, --param, --values, --range or --seeds; without"
                    + " the column seed, every row uses the seed of the scenario (or that of --seed).")
    Path design;

    @Option(names = "--nerve", defaultValue = "PTN",
            description = "hm and ct: the nerve stimulated, which in ct is that of the test pulse (default: ${DEFAULT-VALUE})")
    String nerve;

    @Option(names = "--cond-nerve", defaultValue = "CPN",
            description = "ct: the nerve of the conditioning pulse (default: ${DEFAULT-VALUE})")
    String condNerve;

    @Option(names = "--cond-peak", description = "ct: the intensity of the conditioning pulse (mA);"
            + " without it, that of the scenario")
    Double condPeak;

    @Option(names = "--muscle", defaultValue = "SOL", description = "hm, ct and force: the muscle measured (default: ${DEFAULT-VALUE})")
    String muscle;

    @Option(names = "--m-window", description = "hm and ct: window of the M wave, in ms after the start of the stimulus: FROM:TO"
            + " (default: 2:20)")
    String mWindow;

    @Option(names = "--h-window", description = "hm and ct: window of the H reflex: FROM:TO (default: 20:50)")
    String hWindow;

    @Option(names = "--tract", defaultValue = "CM_ext", description = "force: the descending tract (default: ${DEFAULT-VALUE})")
    String tract;

    @Option(names = "--from", description = "force: start of the window of the measures (ms; default: half of the simulation)")
    Double from;

    @Option(names = "--to", description = "force: end of the window (ms; default: end of the simulation)")
    Double to;

    @Option(names = {"-o", "--out"}, description = "output folder (default: ./varredura)")
    Path out = Path.of("varredura");

    @Option(names = "--keep-runs", description = "writes the results of each simulation too (run-1/, run-2/...)")
    boolean keepRuns;

    @Option(names = "--without", split = ",", paramLabel = "GROUP", description = "leaves these groups of outputs out of the results, separated by commas: force (the forces, the"
            + " muscle, the tendon, the receptors and the joint), emg, membrane (the potentials, the conductances and the"
            + " injected current of the marked neurons). The spikes and the tables are always saved. Everything is"
            + " computed anyway, so what is saved is the same, byte for byte. It spares disk, in the results and in the"
            + " temporary file of the simulation, and the time of writing. A measure of an output"
            + " that is left out is an error")
    List<String> without = List.of();

    /** The groups of {@link #without}, read before anything runs. */
    private Set<OutputGroup> leftOut = Set.of();

    @Option(names = "--seed", description = "replaces the seed of the scenario")
    Long seed;

    @Option(names = "--seeds", paramLabel = "N",
            description = "repeats each value with N seeds: repetition i, from 0 to N-1, uses the seed of the scenario"
                    + " (or that of --seed) plus i, and repetition 0 is the simulation without --seeds. sweep.csv"
                    + " gets the column seed, with one row per simulation, and sweep-summary.csv has, for each value"
                    + " and each measure, n, the mean, the standard deviation (with n-1), the standard error and the"
                    + " 95%% confidence interval of the mean (Student's t). Each value is an independent sample: the"
                    + " same seed does not pair two values, because the value can change how many draws the simulation"
                    + " makes. Not to be used with --param seed.")
    Integer seeds;

    @Option(names = "--duration-ms", description = "replaces the simulated duration (ms)")
    Double durationMs;

    @Option(names = "--threads", description = "threads of the engine in each simulation (default: the cores of"
            + " the CPU; with --parallel, the cores divided among the simulations)")
    Integer threads;

    @Option(names = "--parallel", paramLabel = "P",
            description = "runs up to P simulations of the batch at the same time (default: 1, one after another)."
                    + " Without --threads, each one uses the cores of the CPU divided by P (or by the number of"
                    + " simulations of the batch, if smaller), at least 1. sweep.csv, sweep-summary.csv and run-k/"
                    + " come out in the order of the batch and equal, byte for byte, to those of the runs one after"
                    + " another, whatever the order in which the simulations end; the line [k/total] comes out when"
                    + " each one starts, and Ctrl+C stops them all. Each simulation in progress takes its own memory"
                    + " and its own temporary file of the series, so P of them ask for about P times the heap and the"
                    + " disk of one; while more than one runs, the memory guard only stops them when the memory in"
                    + " use passes the limit, without projecting the growth of each one.")
    Integer parallel;

    /** The Ctrl+C of the batch; visible so that a test can cancel it. */
    Cancellation cancellation;

    /** The memory guard; visible so that a test can give it a heap of its own. */
    MemoryLimit memory;

    @Override
    public Integer call() throws Exception {
        JsonCodec json = new JsonCodec();
        try {
            leftOut = OutputGroup.parse(without);
        } catch (IllegalArgumentException e) {
            System.err.println("error: --without: " + e.getMessage());
            return 2;
        }
        Scenario scenario = RemotoCli.readScenario(scenarioFile);
        if (scenario == null) {
            return 2;
        }
        double fileDurationMs = scenario.durationMs();
        if (seed != null) {
            scenario = scenario.withSeed(seed);
        }
        if (durationMs != null) {
            scenario = scenario.withDuration(durationMs);
        }
        List<String> errors = ScenarioValidator.validate(scenario);
        if (!errors.isEmpty()) {
            errors.forEach(e -> System.err.println("error: " + e));
            return 2;
        }
        if (parallel != null && parallel < 1) {
            System.err.println("error: --parallel is how many simulations to run at the same time, 1 or more: " + parallel);
            return 2;
        }
        if (design != null) {
            return runDesign(json, scenario, fileDurationMs);
        }

        Scenario base;
        Sweep sweep;
        try {
            List<Double> list = values();
            if (protocol != null && !references.isEmpty()) {
                throw new IllegalArgumentException("--reference is for the _coverage measures of --measure; the protocol "
                        + protocol + " has its own measures and would not use it");
            }
            if ("hm".equals(protocol)) {
                Protocols.Prepared p = Protocols.hmCurve(scenario, nerve, muscle, list, window(mWindow), window(hWindow));
                base = durationMs != null ? p.scenario().withDuration(durationMs) : p.scenario();
                sweep = p.sweep();
            } else if ("ct".equals(protocol)) {
                Protocols.Prepared p = Protocols.conditioningTest(scenario, nerve, condNerve, muscle, condPeak, list,
                        window(mWindow), window(hWindow));
                base = durationMs != null ? p.scenario().withDuration(durationMs) : p.scenario();
                sweep = p.sweep();
            } else if ("force".equals(protocol)) {
                Protocols.Prepared p = Protocols.forceVariability(scenario, tract, muscle, list, from, to);
                base = p.scenario();
                sweep = p.sweep();
            } else if (protocol != null) {
                throw new IllegalArgumentException("unknown protocol: " + protocol + " (there are hm, ct and force)");
            } else {
                if (param == null || measures.isEmpty()) {
                    throw new IllegalArgumentException("without --protocol, give --param and at least one --measure");
                }
                base = scenario;
                sweep = new Sweep(ScenarioParameter.parse(param), list, measures());
            }
            // checks the parameter before running
            sweep.parameter().apply(base, list.get(0));
            checkSeeds(sweep, base);
            Sweep.checkSaved(sweep.measures(), leftOut);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            return 2;
        }

        if (protocol == null) {
            inactiveNerve(param, base).ifPresent(System.err::println);
        }
        if (durationMs != null) {
            DurationCheck.warn(base, fileDurationMs);
        }
        CalciumCheck.warn(sweep.values().stream().map(value -> sweep.parameter().apply(base, value)));

        Files.createDirectories(out);

        int repetitions = seeds == null ? 1 : seeds;
        // value by value, and each value with its seeds in a row: run k of the batch (run-k/ of
        // --keep-runs) is row k of sweep.csv, whichever order the runs end in
        List<Double> runValues = new ArrayList<>();
        List<Scenario> runSeeded = new ArrayList<>();
        for (double value : sweep.values()) {
            for (int r = 0; r < repetitions; r++) {
                runValues.add(value);
                // repetition 0 is the scenario as it is: the run without --seeds
                runSeeded.add(r == 0 ? base : base.withSeed(base.seed() + r));
            }
        }
        int total = runValues.size();
        int atOnce = atOnce(total);
        SimulationEngine engine = engine(base, atOnce);
        Cancellation cancellation = this.cancellation != null ? this.cancellation : Cancellation.onShutdown();
        MemoryLimit memory = this.memory != null ? this.memory : MemoryLimit.ofJvm();
        AtomicBoolean stop = new AtomicBoolean();
        List<Sweep.Row> rows;
        List<Long> rowSeeds = runSeeded.stream().map(Scenario::seed).toList();
        SortedMap<Integer, String> stopped = new ConcurrentSkipListMap<>();
        try {
            rows = ParallelRuns.run(total, atOnce, index -> {
                double value = runValues.get(index);
                Scenario run = sweep.parameter().apply(runSeeded.get(index), value);
                MemoryLimit.Run watch = memory.start();
                Kept kept = null;
                try {
                    if (seeds == null) {
                        System.err.printf("[%d/%d] %s = %s%n", index + 1, total, sweep.parameter().spec(), value);
                    } else {
                        System.err.printf("[%d/%d] %s = %s, seed = %d%n", index + 1, total,
                                sweep.parameter().spec(), value, runSeeded.get(index).seed());
                    }
                    // a folder without some of the outputs has the manifest that says which; a complete one is as it was
                    kept = keepRuns && !leftOut.isEmpty() ? keepRow(json, index, run, engine) : null;
                    ResultSink extra = kept != null ? kept.sink() : keepRuns ? keep(json, index, run) : null;
                    double[] measured = Sweep.measure(run, engine, sweep.measures(), extra, index,
                            listener(watch, cancellation, memory, stop), leftOut);
                    if (kept != null) {
                        kept.finish(json, RunStatus.DONE, null);
                    }
                    return new Sweep.Row(value, measured);
                } catch (SimulationCancelledException | OutOfMemoryError e) {
                    finishStopped(kept, json, watch, e);
                    throw e;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                } catch (ModelStoppedException e) {
                    finishStopped(kept, json, watch, e);
                    stopped.put(index, sweep.parameter().spec() + " = " + value + ", seed = "
                            + runSeeded.get(index).seed() + ": " + e.getMessage());
                    return new Sweep.Row(value, empty(sweep.measures()));
                } finally {
                    memory.finish(watch);
                }
            }, stop);
        } catch (SimulationCancelledException cancelled) {
            if (memory.exceeded()) {
                System.err.println(memory.message());
                return MemoryLimit.EXIT_CODE;
            }
            System.err.println("sweep cancelled");
            return 130;
        } catch (OutOfMemoryError e) {
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } finally {
            cancellation.close();
        }

        StringBuilder csv = new StringBuilder();
        if (seeds == null) {
            sweep.writeCsv(rows, csv);
        } else {
            SweepSummary.writeRuns(sweep, rows, rowSeeds, csv);
        }
        StorageFiles.writeAtomically(out.resolve("sweep.csv"), csv.toString().getBytes(StandardCharsets.UTF_8));
        System.out.print(csv);
        System.err.println(out.resolve("sweep.csv").toAbsolutePath());
        if (seeds != null) {
            StringBuilder summary = new StringBuilder();
            SweepSummary.writeSummary(sweep, rows, repetitions, summary);
            Path file = out.resolve(SweepSummary.FILE);
            StorageFiles.writeAtomically(file, summary.toString().getBytes(StandardCharsets.UTF_8));
            System.err.println(file.toAbsolutePath());
        }
        return reportStopped(stopped, total);
    }

    /**
     * The measures of a simulation that the model stopped (issue #198): empty cells, as any measure
     * with no value. The others of the batch go on, because one point outside the range of the model
     * would take with it the hours of the rest.
     */
    private static double[] empty(List<Measure> measures) {
        double[] none = new double[measures.size()];
        Arrays.fill(none, Double.NaN);
        return none;
    }

    /** Says at the end which simulations the model stopped, and why, and gives the exit code. */
    private static int reportStopped(SortedMap<Integer, String> stopped, int total) {
        if (stopped.isEmpty()) {
            return 0;
        }
        System.err.printf("%d of %d simulations stopped, and their measures are empty:%n", stopped.size(), total);
        stopped.values().forEach(why -> System.err.println("  " + why));
        return RemotoCli.MODEL_STOPPED;
    }

    /**
     * The batch of {@code --design}: each row of the file is one simulation, the scenario with the
     * parameters and the seed of the row, run and measured as {@link Sweep#run} runs and measures
     * each value. Every row is checked before the first one runs, so that a mistake in row 900 does
     * not stop a batch hours after it started.
     */
    private int runDesign(JsonCodec json, Scenario base, double fileDurationMs) throws IOException {
        DesignFile plan;
        List<Measure> list;
        try {
            if (protocol != null || param != null || values != null || range != null || seeds != null) {
                throw new IllegalArgumentException("--design already says what changes in each simulation and is not to be"
                        + " used with --protocol, --param, --values, --range or --seeds. To repeat a row with other"
                        + " seeds, put in the design one row for each seed, with the column seed.");
            }
            if (measures.isEmpty()) {
                throw new IllegalArgumentException("with --design, give at least one --measure");
            }
            plan = DesignFile.read(design);
            if (seed != null && plan.seeded()) {
                throw new IllegalArgumentException("--seed is not to be used with the column seed of the design: the"
                        + " column already gives the seed of each row");
            }
            if (durationMs != null && plan.names().contains("durationMs")) {
                throw new IllegalArgumentException("--duration-ms is not to be used with the column durationMs of the"
                        + " design: the column already gives the duration of each row");
            }
            list = measures();
            Sweep.checkSaved(list, leftOut);
            for (Measure m : list) {
                if (plan.names().contains(m.name()) || m.name().equals(DesignFile.SEED)
                        || m.name().equals(DesignFile.ENGINE)) {
                    throw new IllegalArgumentException("the measure " + m.name() + " has the name of a column that"
                            + " the sweep.csv of the design already has (the parameters, " + DesignFile.SEED + " and "
                            + DesignFile.ENGINE + "); give it another name");
                }
            }
            for (DesignFile.Row row : plan.rows()) {
                Scenario scenario;
                try {
                    scenario = plan.scenario(base, row);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("design " + design + ", line " + row.line() + ": "
                            + e.getMessage());
                }
                List<String> wrong = new ArrayList<>(ScenarioValidator.validate(scenario));
                if (wrong.isEmpty() && Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault())) {
                    // what the engine checks only when it loads the scenario, such as the points of
                    // a series in the settings, is found here, before the first row runs
                    try {
                        LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
                    } catch (RuntimeException e) {
                        wrong.add(e.getMessage() != null ? e.getMessage() : e.toString());
                    }
                }
                if (!wrong.isEmpty()) {
                    throw new IllegalArgumentException("design " + design + ", line " + row.line() + ": "
                            + String.join("; ", wrong));
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            return 2;
        }

        for (String name : plan.names()) {
            inactiveNerve(name, base).ifPresent(System.err::println);
        }
        if (durationMs != null) {
            DurationCheck.warn(base, fileDurationMs);
        }
        CalciumCheck.warn(plan.rows().stream().map(row -> plan.scenario(base, row)));

        Files.createDirectories(out);
        int total = plan.rows().size();
        int atOnce = atOnce(total);
        SimulationEngine engine = engine(base, atOnce);
        Cancellation cancellation = this.cancellation != null ? this.cancellation : Cancellation.onShutdown();
        MemoryLimit memory = this.memory != null ? this.memory : MemoryLimit.ofJvm();
        AtomicBoolean stop = new AtomicBoolean();
        List<double[]> results;
        List<Long> rowSeeds = new ArrayList<>();
        for (DesignFile.Row row : plan.rows()) {
            rowSeeds.add(plan.scenario(base, row).seed());
        }
        SortedMap<Integer, String> stopped = new ConcurrentSkipListMap<>();
        try {
            results = ParallelRuns.run(total, atOnce, index -> {
                DesignFile.Row row = plan.rows().get(index);
                Scenario scenario = plan.scenario(base, row);
                MemoryLimit.Run watch = memory.start();
                Kept kept = null;
                try {
                    StringBuilder line = new StringBuilder();
                    for (int c = 0; c < plan.names().size(); c++) {
                        line.append(plan.names().get(c)).append(" = ").append(row.cells().get(c)).append(", ");
                    }
                    System.err.printf("[%d/%d] %sseed = %d%n", index + 1, total, line, scenario.seed());
                    kept = keepRuns ? keepRow(json, index, scenario, engine) : null;
                    double[] measured = Sweep.measure(scenario, engine, list, kept == null ? null : kept.sink(), index,
                            listener(watch, cancellation, memory, stop), leftOut);
                    if (kept != null) {
                        kept.finish(json, RunStatus.DONE, null);
                    }
                    return measured;
                } catch (SimulationCancelledException | OutOfMemoryError e) {
                    finishStopped(kept, json, watch, e);
                    throw e;
                } catch (ModelStoppedException e) {
                    finishStopped(kept, json, watch, e);
                    stopped.put(index, "line " + row.line() + " of the design, seed = " + scenario.seed() + ": "
                            + e.getMessage());
                    return empty(list);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                } finally {
                    memory.finish(watch);
                }
            }, stop);
        } catch (SimulationCancelledException cancelled) {
            if (memory.exceeded()) {
                System.err.println(memory.message());
                return MemoryLimit.EXIT_CODE;
            }
            System.err.println("sweep cancelled");
            return 130;
        } catch (OutOfMemoryError e) {
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } finally {
            cancellation.close();
        }

        StringBuilder csv = new StringBuilder();
        for (String name : plan.names()) {
            csv.append(SweepSummary.csv(name)).append(',');
        }
        csv.append(DesignFile.SEED).append(',').append(DesignFile.ENGINE);
        for (Measure m : list) {
            csv.append(',').append(SweepSummary.csv(m.name()));
        }
        csv.append('\n');
        for (int r = 0; r < results.size(); r++) {
            for (String cell : plan.rows().get(r).cells()) {
                csv.append(cell).append(',');
            }
            csv.append(rowSeeds.get(r)).append(',').append(SweepSummary.csv(engine.version()));
            for (double v : results.get(r)) {
                csv.append(',').append(SweepSummary.number(v));
            }
            csv.append('\n');
        }
        StorageFiles.writeAtomically(out.resolve("sweep.csv"), csv.toString().getBytes(StandardCharsets.UTF_8));
        System.out.print(csv);
        System.err.println(out.resolve("sweep.csv").toAbsolutePath());
        return reportStopped(stopped, total);
    }

    /**
     * Refuses a {@code --seeds} that cannot run as the help says, before anything runs: fewer than
     * one seed, seeds that are already the parameter, or a last seed past the largest long.
     */
    private void checkSeeds(Sweep sweep, Scenario base) {
        if (seeds == null) {
            return;
        }
        if (seeds < 1) {
            throw new IllegalArgumentException("--seeds is how many seeds to run at each value, 1 or more: " + seeds);
        }
        if (sweep.parameter().spec().equals("seed")) {
            throw new IllegalArgumentException("--seeds is not to be used with --param seed: with --param seed the"
                    + " values already are the seeds. To repeat each value of another parameter with several seeds, use"
                    + " --seeds; to run chosen seeds, --param seed --values.");
        }
        if (base.seed() > Long.MAX_VALUE - (seeds - 1)) {
            throw new IllegalArgumentException("with --seeds " + seeds + ", the last seed would pass the largest"
                    + " whole number, counting from the seed " + base.seed() + "; use --seed with a smaller number");
        }
    }

    /** How many runs go at once: {@code --parallel}, but never more than the batch has. */
    private int atOnce(int total) {
        return parallel == null ? 1 : Math.max(1, Math.min(parallel, total));
    }

    /**
     * The engine of the batch, with the threads of each run: {@code --threads} if given, otherwise
     * the cores of the CPU divided among the runs that go at once (issue #77). The results do not
     * depend on the threads ({@code ParallelUpdateTest}), only the wait does.
     */
    private SimulationEngine engine(Scenario base, int atOnce) {
        Integer each = threads;
        if (each == null && atOnce > 1) {
            each = Math.max(1, Runtime.getRuntime().availableProcessors() / atOnce);
        }
        if (atOnce > 1) {
            System.err.printf("up to %d simulations at the same time, with %d threads each%n", atOnce, each);
        }
        return RemotoCli.engines(each).forScenario(base);
    }

    /**
     * What a run of the batch tells and asks: its progress to its own memory watch, and whether to
     * stop, which it must when the batch is cancelled, when the heap is short for any run, or when
     * another run of the batch failed.
     */
    private static Sweep.Listener listener(MemoryLimit.Run watch, Cancellation cancellation, MemoryLimit memory,
                                           AtomicBoolean stop) {
        return new Sweep.Listener() {
            @Override
            public void progress(int i, double fraction) {
                watch.progress(fraction);
            }

            @Override
            public boolean cancelled() {
                return cancellation.cancelled() || memory.exceeded() || stop.get();
            }
        };
    }

    /** The folder of run {@code index} of the batch, for {@code --keep-runs}: its scenario and its results. */
    private ResultSink keep(JsonCodec json, int index, Scenario scenario) {
        Path dir = out.resolve("run-" + (index + 1));
        try {
            Files.createDirectories(dir.resolve("results"));
            StorageFiles.writeAtomically(dir.resolve("config.json"), json.toBytes(scenario));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new CsvGzResultSink(dir.resolve("results"));
    }

    /**
     * Row {@code index} of a design kept with {@code --keep-runs}: the folder {@code run-k/} with what
     * {@code remoto run} writes, the scenario of the row as {@code config.json}, its results and, when
     * the row ends, its manifest, whose {@code scenarioSha256} is the SHA-256 of that {@code config.json}.
     * Each kept row is thus a run like any other, which the index of a study can check.
     */
    private record Kept(Path dir, RunManifest manifest, ResultSink sink) {

        void finish(JsonCodec json, RunStatus status, String error) {
            json.writeAtomically(dir.resolve("manifest.json"), manifest.finished(status, Instant.now(), error));
        }
    }

    /**
     * The manifest of a kept run that stopped, the one that remoto run would write. With runs side by side,
     * the one that the memory guard stopped fails, and the others were cancelled.
     */
    private static void finishStopped(Kept kept, JsonCodec json, MemoryLimit.Run watch, Throwable e) {
        if (kept == null) {
            return;
        }
        if (e instanceof SimulationCancelledException && !watch.exceeded()) {
            kept.finish(json, RunStatus.CANCELED, "cancelled");
        } else {
            kept.finish(json, RunStatus.FAILED, e instanceof SimulationCancelledException ? watch.manifestError()
                    : e instanceof OutOfMemoryError ? "memory: ran out of memory" : e.getMessage());
        }
    }

    private Kept keepRow(JsonCodec json, int index, Scenario scenario, SimulationEngine engine) throws IOException {
        Path dir = out.resolve("run-" + (index + 1));
        Files.createDirectories(dir.resolve("results"));
        byte[] config = json.toBytes(scenario);
        StorageFiles.writeAtomically(dir.resolve("config.json"), config);
        Instant now = Instant.now();
        // with the seed of the subject, as remoto run writes it (issue #123): a design may go through subjects
        RunManifest manifest = new RunManifest(Ids.newId(), "cli", scenario.id(), scenario.name(),
                Hashing.sha256Hex(config), scenario.seed(), engine.version(), RunStatus.RUNNING, now, now, null,
                null, false, null, null, br.remoto.core.engine.legacy.LegacySettings.subjectSeedOf(scenario),
                OutputGroup.keys(leftOut));
        return new Kept(dir, manifest, new CsvGzResultSink(dir.resolve("results")));
    }

    /** The measures of the batch, each coverage with the reference given for it. */
    private List<Measure> measures() {
        Map<String, ReferenceFile> files = new LinkedHashMap<>();
        for (String reference : references) {
            int equals = reference.indexOf('=');
            if (equals <= 0 || equals == reference.length() - 1) {
                throw new IllegalArgumentException("--reference is QUANTITY=FILE[:COLUMN], for example"
                        + " rate=recordings.csv:rate (quantities: rate, isicv, cv2): " + reference);
            }
            String key = reference.substring(0, equals).trim();
            String quantity = key.toLowerCase(Locale.ROOT);
            if (files.put(key, ReferenceFile.read(reference.substring(equals + 1), quantity)) != null) {
                throw new IllegalArgumentException("--reference given twice for " + key);
            }
        }
        Set<String> used = new HashSet<>();
        List<Measure> result = new ArrayList<>();
        for (String text : measures) {
            Measure m = Measure.parse(text);
            if (m.needsReference()) {
                String function = m.function().text();
                String quantity = function.substring(0, function.length() - "_coverage".length());
                // the reference of this very measure first, then the one of its quantity
                String key = files.containsKey(m.name()) ? m.name() : quantity;
                ReferenceFile file = files.get(key);
                if (file == null) {
                    throw new IllegalArgumentException("the measure " + m.name() + " needs a reference distribution:"
                            + " --reference " + quantity + "=FILE[:COLUMN]");
                }
                used.add(key);
                m = m.withReference(file.values());
            }
            result.add(m);
        }
        for (Map.Entry<String, ReferenceFile> e : files.entrySet()) {
            if (!used.contains(e.getKey())) {
                throw new IllegalArgumentException("--reference " + e.getKey() + " is of no use to any measure: the"
                        + " quantities are rate, isicv and cv2, of the measures rate_coverage, isicv_coverage and"
                        + " cv2_coverage");
            }
            System.err.printf("reference of %s: %s, column %s, %d values%n", e.getKey(), e.getValue().file(),
                    e.getValue().column(), e.getValue().values().length);
        }
        return result;
    }

    private List<Double> values() {
        if (values != null && range != null) {
            throw new IllegalArgumentException("use --values or --range, not both");
        }
        if (values != null && !values.isEmpty()) {
            return values;
        }
        if (range != null) {
            String[] f = range.split(":");
            if (f.length != 3) {
                throw new IllegalArgumentException("--range is FROM:TO:STEP, for example 5:40:1");
            }
            return Sweep.range(Double.parseDouble(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]));
        }
        throw new IllegalArgumentException("give the values of the parameter with --values or --range");
    }

    private static double[] window(String text) {
        if (text == null) {
            return null;
        }
        String[] f = text.split(":");
        if (f.length != 2) {
            throw new IllegalArgumentException("invalid window: " + text + " (use FROM:TO, in ms)");
        }
        return new double[] {Double.parseDouble(f[0]), Double.parseDouble(f[1])};
    }

    /**
     * The warning for a {@code --param} on a column of a nerve that is off in the scenario: the
     * value changes, the nerve sends no pulse whatever it is, and every row of the table comes out
     * the same (issue #60: the example of the guide swept the intensity of the PTN of A1,
     * where it is off, over 36 runs of 5 s). Only the first nerve that matches the keys is looked
     * at, as {@link ScenarioParameter#read} does.
     */
    static Optional<String> inactiveNerve(String param, Scenario scenario) {
        String[] parts = param == null ? new String[0] : param.trim().split(":");
        if (parts.length != 3 || !parts[0].trim().equals("NERVE") || parts[2].trim().equals("ACTIVE")) {
            return Optional.empty();
        }
        Object active;
        try {
            active = ScenarioParameter.parse(parts[0] + ":" + parts[1] + ":ACTIVE").read(scenario);
        } catch (RuntimeException e) {
            return Optional.empty(); // the parameter itself was checked before
        }
        boolean off = active instanceof Number n ? n.doubleValue() == 0 : Boolean.FALSE.equals(active);
        if (!off) {
            return Optional.empty();
        }
        return Optional.of("warning: the nerve of " + param.trim() + " is off (ACTIVE=0) in the scenario, and --param"
                + " only changes the value: every row will come out the same. Turn the nerve on in the scenario ("
                + parts[0] + ":" + parts[1] + ":ACTIVE) or use --protocol hm or ct, which turn it on.");
    }
}
