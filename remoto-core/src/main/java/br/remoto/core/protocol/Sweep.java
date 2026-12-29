package br.remoto.core.protocol;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * A batch protocol: the same scenario run once for each value of a parameter, with measures of each
 * simulation. It is what the ReMoto in Fortran did in scripts, as the recruitment curve of the H
 * reflex and the M wave (the intensity of the stimulus) and the force variability (the descending
 * command); the ready protocols are in {@link Protocols}.
 *
 * <p>The simulations run one after another, each with the seed of the scenario (for repetitions with
 * different draws, the parameter is the {@code seed} itself).
 */
public record Sweep(ScenarioParameter parameter, List<Double> values, List<Measure> measures) {

    /** The result of a simulation: the value of the parameter and the measures, in the order of {@link #measures}. */
    public record Row(double value, double[] measures) {
    }

    /** Acompanha o lote. */
    public interface Listener {

        default void started(int index, double value) {
        }

        /** The fraction of the simulation {@code index} already run. */
        default void progress(int index, double fraction) {
        }

        default void finished(int index, Row row) {
        }

        /**
         * Whether the batch was cancelled. It is asked from inside the progress watcher of the engine, on
         * a thread that is not that of the caller of {@link Sweep#run}, so the answer has to come from a
         * shared state, never from the state of the current thread.
         */
        default boolean cancelled() {
            return false;
        }
    }

    public Sweep {
        if (parameter == null || values == null || values.isEmpty() || measures == null || measures.isEmpty()) {
            throw new IllegalArgumentException("a batch needs a parameter, values and measures");
        }
        values = List.copyOf(values);
        measures = List.copyOf(measures);
        for (Measure m : measures) {
            // before the first simulation, not at the end of it
            if (m.needsReference() && m.reference() == null) {
                throw new IllegalArgumentException("the measure " + m.name() + " (" + m.function().text()
                        + ") needs a reference distribution");
            }
        }
    }

    /** Os valores de {@code from} a {@code to} (inclusive), de {@code step} em {@code step}. */
    public static List<Double> range(double from, double to, double step) {
        if (!(step > 0) || to < from) {
            throw new IllegalArgumentException("invalid range: from " + from + " to " + to + " in steps of " + step);
        }
        List<Double> values = new ArrayList<>();
        int n = (int) Math.floor((to - from) / step + 1e-9);
        if (n > 10_000) {
            throw new IllegalArgumentException("too many values: " + (n + 1));
        }
        for (int i = 0; i <= n; i++) {
            values.add(Math.round((from + i * step) * 1e9) / 1e9);
        }
        return values;
    }

    /**
     * Runs the batch.
     *
     * @param base the scenario to start from
     * @param extra for each simulation, one more sink for all the results (to store them); null to
     *     measure only
     */
    public List<Row> run(Scenario base, SimulationEngine engine, IntFunction<ResultSink> extra, Listener listener) {
        Listener l = listener != null ? listener : new Listener() {
        };
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            double value = values.get(i);
            l.started(i, value);
            Scenario scenario = parameter.apply(base, value);
            Row row = new Row(value, measure(scenario, engine, measures, extra == null ? null : extra.apply(i), i, l));
            rows.add(row);
            l.finished(i, row);
        }
        return rows;
    }

    /**
     * Runs one simulation and measures it: what {@link #run} does with each value, for a scenario
     * built elsewhere, such as a row of the design of {@code remoto sweep --design} (issue #121).
     * The listener gets the progress and is asked about cancellation, under {@code index}; it is not
     * told that the run started or finished.
     *
     * @param extra a destination for all the results besides the measures (to keep them); null to
     *     only measure
     * @return the measures, in the order of {@code measures}
     */
    public static double[] measure(Scenario scenario, SimulationEngine engine, List<Measure> measures,
                                   ResultSink extra, int index, Listener listener) {
        return measure(scenario, engine, measures, extra, index, listener, Set.of());
    }

    /**
     * As the other {@code measure}, in a run that does not save the groups of {@code leftOut} (issue
     * #255). A measure of an output of one of them is an error, before the run starts.
     */
    public static double[] measure(Scenario scenario, SimulationEngine engine, List<Measure> measures,
                                   ResultSink extra, int index, Listener listener, Set<OutputGroup> leftOut) {
        checkSaved(measures, leftOut);
        Listener l = listener != null ? listener : new Listener() {
        };
        Collector collector = new Collector(measures, extra);
        engine.run(scenario, new RunContext() {
            @Override
            public void progress(double fraction) {
                l.progress(index, fraction);
            }

            @Override
            public boolean isCancelled() {
                return l.cancelled();
            }

            @Override
            public ResultSink results() {
                return collector;
            }

            @Override
            public Set<OutputGroup> leftOut() {
                return leftOut;
            }
        });
        return collector.measure();
    }

    /**
     * Refuses a measure of an output that the run does not save: without this the batch would run to
     * the end of the first simulation to find that there is nothing to measure.
     */
    public static void checkSaved(List<Measure> measures, Set<OutputGroup> leftOut) {
        for (Measure m : measures) {
            for (String output : m.outputs()) {
                OutputGroup group = OutputGroup.of(output);
                if (group != null && leftOut.contains(group)) {
                    throw new IllegalArgumentException("the measure " + m.name() + " needs the output " + output
                            + ", which the simulation would not save: it is of the group \"" + group.key()
                            + "\", left out by the request");
                }
            }
        }
    }

    /** As linhas em CSV: o parâmetro e as medidas. */
    public void writeCsv(List<Row> rows, Appendable out) throws IOException {
        out.append(csv(parameter.spec()));
        for (Measure m : measures) {
            out.append(',').append(csv(m.name()));
        }
        out.append('\n');
        for (Row row : rows) {
            out.append(number(row.value()));
            for (double v : row.measures()) {
                out.append(',').append(number(v));
            }
            out.append('\n');
        }
    }

    private static String number(double v) {
        if (Double.isNaN(v)) {
            return "";
        }
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : String.format(Locale.ROOT, "%.6g", v);
    }

    private static String csv(String text) {
        return text.contains(",") || text.contains("\"") ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
    }

    /** Keeps the outputs that the measures use and passes everything on to the extra sink, if any. */
    private static final class Collector implements ResultSink {

        private final List<Measure> measures;
        private final ResultSink extra;
        private final Set<String> wanted = new HashSet<>();
        private final Map<String, double[][]> series = new HashMap<>();
        private final Map<String, Object[]> spikes = new HashMap<>();

        Collector(List<Measure> measures, ResultSink extra) {
            this.measures = measures;
            this.extra = extra;
            measures.forEach(m -> wanted.addAll(m.outputs()));
        }

        @Override
        public void series(String name, String unit, double[] timeMs, double[] values) {
            if (wanted.contains(name)) {
                series.put(name, new double[][] {timeMs, values});
            }
            if (extra != null) {
                extra.series(name, unit, timeMs, values);
            }
        }

        @Override
        public void spikes(String name, int[] units, double[] timeMs) {
            if (wanted.contains(name)) {
                spikes.put(name, new Object[] {units, timeMs});
            }
            if (extra != null) {
                extra.spikes(name, units, timeMs);
            }
        }

        @Override
        public void table(String name, List<Column> columns) {
            if (extra != null) {
                extra.table(name, columns);
            }
        }

        double[] measure() {
            return evaluate(measures, series, spikes);
        }
    }

    /**
     * The values of the measures of one run, from its outputs: {@code series} by name, time and
     * values ({@code {timeMs, values}}), and {@code spikes} by name, units and times
     * ({@code {int[] units, double[] timeMs}}). A train that is not there has no spikes (the engine
     * writes only trains with spikes); a series that is not there is an error. The web application
     * measures the stored runs of a batch with it (issue #76), as the sweep measures its runs.
     */
    public static double[] evaluate(List<Measure> measures, Map<String, double[][]> series,
                                    Map<String, Object[]> spikes) {
        double[] result = new double[measures.size()];
        for (int k = 0; k < result.length; k++) {
            Measure m = measures.get(k);
            if (m.function().spikes()) {
                // a train that did not come: no spike (the engine only writes trains with spikes)
                Object[] none = {new int[0], new double[0]};
                Object[] s = spikes.getOrDefault(m.output(), none);
                if (m.outputs().size() == 2) {
                    Object[] other = spikes.getOrDefault(m.outputs().get(1), none);
                    result[k] = m.ofSpikes((int[]) s[0], (double[]) s[1], (int[]) other[0], (double[]) other[1]);
                } else {
                    result[k] = m.ofSpikes((int[]) s[0], (double[]) s[1]);
                }
            } else {
                double[][] s = series.get(m.output());
                if (s == null) {
                    throw new IllegalArgumentException("the simulation has no series " + m.output()
                            + " (measure " + m.name() + ")");
                }
                result[k] = m.ofSeries(s[0], s[1]);
            }
        }
        return result;
    }
}
