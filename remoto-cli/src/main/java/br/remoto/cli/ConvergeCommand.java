package br.remoto.cli;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.engine.legacy.LegacyCommandWindows;
import br.remoto.core.model.ModelStoppedException;
import br.remoto.core.scenario.Scenario;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

/**
 * Tells whether the result of a scenario depends on the integration step.
 *
 * <p>Why it exists: ReMoto is a hybrid system, with continuous equations integrated by a 4th-order
 * Runge-Kutta and discrete threshold events detected only at the boundary of a step. A spike whose
 * peak crosses the threshold between two samples does not exist, and changing the step changes which
 * marginal crossings are seen.
 *
 * <p><b>But the engine converges, and most of what this tool measures is not that.</b> Measured on
 * 2026-11-29 with a scenario whose realization is fixed on purpose (a Gaussian descending tract,
 * which draws per spike and not per step, and no afferents), the convergence is of <b>order 1.01</b>
 * and the discretization error at the default step of 0.05 ms is <b>0.15%</b>. In the equivalent
 * scenario with Poisson and afferents, the first halving of the step gives <b>1.71% ± 1.20</b>:
 * twenty-two times larger, with a spread a hundred and fifty times larger.
 *
 * <p>The difference is that the stochastic generators draw <b>once per step</b>
 * ({@code TractSpikeGenerator.poisson}, {@code AfferentFiber.generate}), so halving the step doubles
 * the draws and <b>changes the realization</b>. Each rung of the ladder is a different sample, and
 * not a better approximation of the same trajectory.
 *
 * <p>That is why the command also measures the <b>noise floor</b>: the same configuration, at the
 * same step, with different seeds ({@code --seeds}). A variation that does not pass that floor is
 * the draw, not the step, and is reported apart. Without it, as this tool was until 2026-11-29, the
 * verdict "SENSITIVE TO THE STEP" came out for scenarios whose engine converges well.
 *
 * <p>The command runs the same scenario with the step of the file, half of it and so on, and
 * compares the mean force of each muscle, the spike count and the time of the first spike. It
 * returns 0 when the measures are stable within the tolerance and 3 when they are not.
 *
 * <p><b>The measurement window is the scenario's.</b> Every measure is taken from the moment the
 * first timed input of the scenario starts (a descending command, an injected current, a nerve
 * stimulation, an imposed signal: {@link LegacyCommandWindows#firstStart}) to the end of the run.
 * Until December 2026 the window was the whole run for every scenario, and in Phase 2 a fixed
 * first second: scenario 42, whose command starts at 3 s, was compared over two empty windows, and
 * a scenario with a late command averaged its force over the silence before it. The end stays at
 * the end of the run, because a response follows its input: the H reflex comes after a 5 ms
 * stimulus ends. A scenario with no timed input (tracts firing for the whole run) is measured over
 * the whole run, as before; {@code --window-ms} sets the window by hand.
 */
@Command(name = "converge",
        description = "Runs the scenario with smaller and smaller steps and says whether the result is stable.")
final class ConvergeCommand implements Callable<Integer> {

    @Parameters(arity = "1", description = "JSON file of the scenario")
    Path file;

    @Option(names = "--duration-ms", description = "replaces the simulated duration (ms)")
    Double durationMs;

    @Option(names = "--refinements", description = "how many steps to compare, each one half of the "
            + "one before (default: ${DEFAULT-VALUE})")
    int refinements = 3;

    @Option(names = "--tolerance", description = "relative change accepted between two steps, in "
            + "percent (default: ${DEFAULT-VALUE})")
    double tolerance = 1.0;

    @Option(names = "--threads", description = "threads of the engine (default: the cores of the CPU)")
    Integer threads;

    @Option(names = "--seed", description = "replaces the seed of the scenario")
    Long seed;

    @Option(names = "--seeds", description = "how many seeds to run at the coarsest step, to "
            + "measure the noise floor between realizations; 1 turns it off (default: ${DEFAULT-VALUE})")
    int seeds = 3;

    @Option(names = "--window-ms", paramLabel = "START:END",
            description = "measurement window in ms, as 2000:12000 or 2000: (to the end); default: from the start "
                    + "of the first timed input of the scenario to the end of the run")
    String windowMs;

    Cancellation cancellation;

    /** Where the measures are taken, in ms, [from, to), and why there. */
    record Window(double from, double to, String reason) {
        boolean contains(double t) {
            return t >= from && t < to;
        }
    }

    private Window window;

    private final MemoryLimit memory = MemoryLimit.ofJvm();

    @Override
    public Integer call() {
        try {
            return converge();
        } catch (SimulationCancelledException e) {
            // only the memory guard gets here: a Ctrl+C is handled where each run is started
            System.err.println(memory.message());
            return MemoryLimit.EXIT_CODE;
        } catch (OutOfMemoryError e) {
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } catch (ModelStoppedException e) {
            System.err.println("the comparison stopped: " + e.getMessage());
            return RemotoCli.MODEL_STOPPED;
        }
    }

    private Integer converge() {
        if (refinements < 2) {
            System.err.println("--refinements has to be at least 2: without two steps there is nothing to compare");
            return 2;
        }
        if (cancellation == null) {
            cancellation = Cancellation.onShutdown();
        }

        Scenario base = RemotoCli.readScenario(file);
        if (base == null) {
            return 2;
        }
        double fileDurationMs = base.durationMs();
        if (durationMs != null) {
            base = base.withDuration(durationMs);
        }
        if (seed != null) {
            base = base.withSeed(seed);
        }

        if (durationMs != null) {
            DurationCheck.warn(base, fileDurationMs);
        }
        CalciumCheck.warn(Stream.of(base));

        SimulationEngine engine = RemotoCli.engines(threads).forScenario(base);

        try {
            window = window(base, windowMs);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            return 2;
        }

        System.out.printf("scenario %s, %.0f ms simulated, seed %d%n",
                base.id() == null ? file.getFileName() : base.id(), base.durationMs(), base.seed());
        System.out.printf("measurement window: %s to %s ms (%s)%n", trim(window.from()), trim(window.to()),
                window.reason());
        System.out.printf("tolerance: %s%% between two consecutive steps%n%n", trim(tolerance));

        List<Double> steps = new ArrayList<>();
        Map<Double, Measures> byStep = new LinkedHashMap<>();
        double step = base.stepMs();
        for (int i = 0; i < refinements; i++) {
            if (cancellation.cancelled()) {
                System.err.println("cancelled");
                return 130;
            }
            steps.add(step);
            long started = System.nanoTime();
            try {
                byStep.put(step, measure(engine, base.withStep(step)));
            } catch (SimulationCancelledException e) {
                if (memory.exceeded()) {
                    throw e;
                }
                System.err.println("cancelled");
                return 130;
            }
            System.out.printf("step %-9s %6.1f s of wall clock%n", trim(step), (System.nanoTime() - started) / 1e9);
            step /= 2;
        }

        return report(steps, byStep, floor(engine, base, steps.get(0)));
    }

    /**
     * The noise floor between realizations: the same configuration, at the same step, with different
     * seeds. It gives the relative spread of the force of each muscle, in percent, and that of the
     * first spike, in ms.
     *
     * <p><b>Why this exists.</b> Refining the step does not compare two approximations of the same
     * trajectory: the stochastic generators of ReMoto draw once per step
     * ({@code TractSpikeGenerator.poisson}, {@code AfferentFiber.generate}), so halving the step
     * doubles the draws and <b>changes the realization</b>. Each rung of the ladder is a different
     * sample, and without this floor the tool reported as "sensitive to the step" a variation that is,
     * for the most part, the draw being made again.
     *
     * <p>Measured on 2026-11-29: in a scenario whose realization is fixed on purpose (a Gaussian tract,
     * which draws per spike, and no afferents) the convergence is of order 1.01 and the discretization
     * error at the default step is 0.15%. In the same scenario with Poisson and afferents, the first
     * halving gives 1.71% ± 1.20: twenty-two times larger, and almost all of it realization.
     */
    private record Floor(Map<String, Double> force, Map<String, Double> first) {
    }

    private Floor floor(SimulationEngine engine, Scenario base, double step) {
        Map<String, Double> spread = new TreeMap<>();
        Map<String, Double> firstSpread = new TreeMap<>();
        if (seeds <= 1) {
            return new Floor(spread, firstSpread);
        }
        System.out.printf("%nnoise floor: %d seeds at the step %s%n", seeds, trim(step));

        Map<String, List<Double>> samples = new TreeMap<>();
        Map<String, List<Double>> firstSamples = new TreeMap<>();
        for (int i = 0; i < seeds; i++) {
            if (cancellation.cancelled()) {
                return new Floor(spread, firstSpread);
            }
            Scenario sample = base.withStep(step).withSeed(base.seed() + i * 1000L + 1);
            try {
                Measures m = measure(engine, sample);
                m.force().forEach((n, f) -> samples.computeIfAbsent(n, k -> new ArrayList<>()).add(f));
                m.first().forEach((n, f) ->
                        firstSamples.computeIfAbsent(n, k -> new ArrayList<>()).add(f));
            } catch (SimulationCancelledException e) {
                if (memory.exceeded()) {
                    throw e;
                }
                return new Floor(spread, firstSpread);
            }
        }
        samples.forEach((name, values) -> {
            double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            if (mean == 0) {
                return;
            }
            double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0);
            double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(0);
            spread.put(name, (max - min) / StrictMath.abs(mean) * 100);
        });
        firstSamples.forEach((name, values) -> {
            double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0);
            double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(0);
            firstSpread.put(name, max - min);
        });
        spread.forEach((n, d) -> System.out.printf(
                "  %-6s spread between seeds: %+.3g%% in the force, %.4g ms in the first spike%n",
                n, d, firstSpread.getOrDefault(n, Double.NaN)));
        return new Floor(spread, firstSpread);
    }

    // ----------------------------------------------------------------- comparison

    private Integer report(List<Double> steps, Map<Double, Measures> byStep, Floor floors) {
        Map<String, Double> floor = floors.force();
        List<String> sensitive = new ArrayList<>();
        List<String> withinNoise = new ArrayList<>();

        for (int i = 1; i < steps.size(); i++) {
            double coarse = steps.get(i - 1);
            double fine = steps.get(i);
            Measures a = byStep.get(coarse);
            Measures b = byStep.get(fine);

            System.out.printf("%n%s -> %s%n", trim(coarse), trim(fine));
            System.out.printf("  %-6s %14s %14s %10s %12s%n",
                    "muscle", "force (coarse)", "force (fine)", "change", "spikes");

            for (String name : a.force.keySet()) {
                double fa = a.force.get(name);
                Double fb = b.force.get(name);
                int da = a.spikes.getOrDefault(name, 0);
                int db = b.spikes.getOrDefault(name, 0);

                String change;
                if (fb == null) {
                    change = "no series";
                    sensitive.add("%s: the force series disappears with the step %s".formatted(name, trim(fine)));
                } else if (fa == 0 && fb == 0) {
                    change = "0 = 0";
                } else {
                    double rel = relative(fa, fb);
                    change = "%+.3g%%".formatted(rel);
                    Double noise = floor.get(name);
                    if (rel > tolerance) {
                        String text = "%s: the mean force changes %+.3g%% from %s to %s"
                                .formatted(name, rel, trim(coarse), trim(fine));
                        if (noise != null && rel <= noise) {
                            withinNoise.add(text + ", below the floor of %+.3g%%".formatted(noise));
                        } else {
                            sensitive.add(noise == null ? text
                                    : text + " (noise floor: %+.3g%%)".formatted(noise));
                        }
                    }
                }

                System.out.printf("  %-6s %14.6g %14s %10s %12s%n", name, fa,
                        fb == null ? "-" : "%.6g".formatted(fb), change, "%d -> %d".formatted(da, db));

                // A spike that appears or disappears is categorical: not a small variation, but another
                // result. It is the case that matters most, and no tolerance covers it.
                if ((da == 0) != (db == 0)) {
                    sensitive.add(("%s: %d spike(s) with the step %s and %d with %s — the step "
                            + "decides whether the neuron fires")
                            .formatted(name, da, trim(coarse), db, trim(fine)));
                } else if (da > 0 && relative(da, db) > tolerance) {
                    String text = "%s: the spike count changes %+.3g%% from %s to %s"
                            .formatted(name, relative(da, db), trim(coarse), trim(fine));
                    Double spikeNoise = floor.get(name);
                    if (spikeNoise != null && relative(da, db) <= spikeNoise) {
                        withinNoise.add(text + ", below the floor of %+.3g%%".formatted(spikeNoise));
                    } else {
                        sensitive.add(text);
                    }
                }

                Double pa = a.first.get(name);
                Double pb = b.first.get(name);
                if (pa != null && pb != null && StrictMath.abs(pb - pa) > coarse) {
                    double shift = StrictMath.abs(pb - pa);
                    Double firstFloor = floors.first().get(name);
                    String text = "%s: the first spike moves %.4g ms from %s to %s, more than one step"
                            .formatted(name, shift, trim(coarse), trim(fine));
                    if (firstFloor != null && shift <= firstFloor) {
                        withinNoise.add(text + ", below the floor of %.4g ms".formatted(firstFloor));
                    } else {
                        sensitive.add(firstFloor == null ? text
                                : text + " (noise floor: %.4g ms)".formatted(firstFloor));
                    }
                }
            }
        }

        System.out.println();
        if (!withinNoise.isEmpty()) {
            System.out.println("WITHIN THE NOISE BETWEEN REALIZATIONS (not a sensitivity to the step):");
            withinNoise.forEach(s -> System.out.println("  - " + s));
            System.out.println();
        }
        if (sensitive.isEmpty()) {
            System.out.println(withinNoise.isEmpty()
                    ? "STABLE: no measure changed beyond the tolerance when the step was refined."
                    : "STABLE: what changed does not pass the noise floor between seeds.");
            return 0;
        }
        System.out.println("SENSITIVE TO THE STEP:");
        sensitive.forEach(s -> System.out.println("  - " + s));
        System.out.println();
        System.out.println("The result of this scenario changes with the step BEYOND what a change of seed");
        System.out.println("already explains. Before publishing, state the step used and treat what changes");
        System.out.println("with it as uncertain. A spike that appears or disappears is usually a threshold");
        System.out.println("crossing right at the boundary of a step, and not a lack of precision of the");
        System.out.println("integration.");
        if (seeds <= 1) {
            System.out.println();
            System.out.println("NOTE: --seeds 1 turned the noise floor off. Refining the step doubles the draws");
            System.out.println("of the stochastic generators and CHANGES the realization, so part of what is above");
            System.out.println("can be the draw and not the discretization. Run it without --seeds 1.");
        }
        return 3;
    }

    private static double relative(double a, double b) {
        return a == 0 ? Double.POSITIVE_INFINITY : StrictMath.abs(b - a) / StrictMath.abs(a) * 100;
    }

    // ----------------------------------------------------------------- measurement

    private record Measures(Map<String, Double> force,
                            Map<String, Integer> spikes,
                            Map<String, Double> first) {
    }

    private Measures measure(SimulationEngine engine, Scenario scenario) {
        try {
            return measured(engine, scenario);
        } catch (ModelStoppedException e) {
            throw e.of("step " + trim(scenario.stepMs()) + " ms, seed " + scenario.seed());
        }
    }

    private Measures measured(SimulationEngine engine, Scenario scenario) {
        memory.next();
        Map<String, Double> force = new TreeMap<>();
        Map<String, Integer> spikes = new TreeMap<>();
        Map<String, Double> first = new TreeMap<>();

        engine.run(scenario, new RunContext() {
            @Override
            public void progress(double fraction) {
                memory.progress(fraction);
            }

            @Override
            public boolean isCancelled() {
                return memory.exceeded();
            }

            @Override
            public ResultSink results() {
                return new ResultSink() {
                    @Override
                    public void series(String name, String unit, double[] timeMs, double[] values) {
                        // only the force of the whole muscle: that of each unit depends on which
                        // units the scenario stores, and cannot be compared between scenarios
                        if (!name.startsWith("forca-") || name.startsWith("forca-um-")) {
                            return;
                        }
                        // only the samples inside the measurement window
                        double sum = 0;
                        int n = 0;
                        for (int i = 0; i < values.length; i++) {
                            if (window.contains(timeMs[i])) {
                                sum += values[i];
                                n++;
                            }
                        }
                        force.put(name.substring("forca-".length()), n == 0 ? Double.NaN : sum / n);
                    }

                    @Override
                    public void spikes(String name, int[] units, double[] timeMs) {
                        if (!name.startsWith("disparos-")) {
                            return;
                        }
                        // spikes inside the window; the first one is the first after the window opens
                        String muscle = name.substring("disparos-".length());
                        int n = 0;
                        double min = Double.POSITIVE_INFINITY;
                        for (double t : timeMs) {
                            if (window.contains(t)) {
                                n++;
                                min = StrictMath.min(min, t);
                            }
                        }
                        spikes.put(muscle, n);
                        if (n > 0) {
                            first.put(muscle, min);
                        }
                    }

                    @Override
                    public void table(String name, List<Column> columns) {
                    }
                };
            }
        });
        return new Measures(force, spikes, first);
    }

    /**
     * The measurement window of {@code scenario}: the one given with {@code --window-ms}, or from
     * the start of its first timed input to the end of the run, or the whole run.
     *
     * @throws IllegalArgumentException with the message for the user, when the window is malformed
     *                                  or falls outside the run (there would be nothing to measure)
     */
    static Window window(Scenario scenario, String option) {
        double end = scenario.durationMs();
        Window w;
        if (option != null) {
            String[] parts = option.split(":", -1);
            if (parts.length != 2 || parts[0].isBlank()) {
                throw new IllegalArgumentException("--window-ms takes START:END in ms, as 2000:12000, or START:"
                        + " to go to the end; got \"" + option + "\"");
            }
            double from;
            double to;
            try {
                from = Double.parseDouble(parts[0].trim());
                to = parts[1].isBlank() ? end : Double.parseDouble(parts[1].trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("--window-ms: \"" + option + "\" is not two numbers in ms");
            }
            if (from < 0 || to <= from) {
                throw new IllegalArgumentException("--window-ms: the end (" + trim(to) + " ms) has to come after the"
                        + " start (" + trim(from) + " ms), and the start cannot be negative");
            }
            if (to > end) {
                throw new IllegalArgumentException("--window-ms: the window goes to " + trim(to) + " ms, after the end"
                        + " of the run (" + trim(end) + " ms); raise --duration-ms or shorten the window");
            }
            w = new Window(from, to, "given in --window-ms");
        } else {
            OptionalDouble start = LegacyCommandWindows.firstStart(scenario);
            if (start.isPresent() && start.getAsDouble() > 0) {
                w = new Window(start.getAsDouble(), end,
                        "from the scenario: the first timed input starts at " + trim(start.getAsDouble()) + " ms");
            } else {
                w = new Window(0, end, start.isPresent() ? "from the scenario: the inputs start at 0 ms"
                        : "the whole run: the scenario has no timed input");
            }
        }
        if (w.from() >= end) {
            throw new IllegalArgumentException(("the measurement window starts at %s ms (%s), and the run ends at"
                    + " %s ms: there is nothing to measure. Raise --duration-ms or give the window in --window-ms.")
                    .formatted(trim(w.from()), w.reason(), trim(end)));
        }
        return w;
    }

    /**
     * The step as the person wrote it, and not its exact binary expansion.
     *
     * <p>{@code new BigDecimal(0.05)} gives 0.05000000000000000277555756156289135105907917022705078125,
     * which is the true binary value and makes the report unreadable. {@code BigDecimal.valueOf} goes
     * through {@code Double.toString} and gives "0.05".
     */
    private static String trim(double v) {
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
}
