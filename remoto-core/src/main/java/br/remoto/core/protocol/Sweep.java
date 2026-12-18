package br.remoto.core.protocol;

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
 * Um protocolo em lote: o mesmo cenário rodado uma vez para cada valor de um parâmetro, com
 * medidas de cada simulação. É o que o ReMoto em Fortran fazia em scripts, como a curva de
 * recrutamento do reflexo H e da onda M (a intensidade do estímulo) e a variabilidade da força
 * (o comando descendente); os protocolos prontos estão em {@link Protocols}.
 *
 * <p>As simulações rodam uma depois da outra, cada uma com a seed do cenário (para repetições com
 * sorteios diferentes, o parâmetro é a própria {@code seed}).
 */
public record Sweep(ScenarioParameter parameter, List<Double> values, List<Measure> measures) {

    /** O resultado de uma simulação: o valor do parâmetro e as medidas, na ordem de {@link #measures}. */
    public record Row(double value, double[] measures) {
    }

    /** Acompanha o lote. */
    public interface Listener {

        default void started(int index, double value) {
        }

        /** Fração da simulação {@code index} já rodada. */
        default void progress(int index, double fraction) {
        }

        default void finished(int index, Row row) {
        }

        /**
         * Se o lote foi cancelado. É consultado de dentro do vigia de progresso do motor, numa
         * thread que não é a de quem chamou {@link Sweep#run}, então a resposta tem de vir de um
         * estado compartilhado — nunca do estado da thread corrente.
         */
        default boolean cancelled() {
            return false;
        }
    }

    public Sweep {
        if (parameter == null || values == null || values.isEmpty() || measures == null || measures.isEmpty()) {
            throw new IllegalArgumentException("o lote precisa de um parâmetro, valores e medidas");
        }
        values = List.copyOf(values);
        measures = List.copyOf(measures);
        for (Measure m : measures) {
            // before the first simulation, not at the end of it
            if (m.needsReference() && m.reference() == null) {
                throw new IllegalArgumentException("a medida " + m.name() + " (" + m.function().text()
                        + ") precisa de uma distribuição de referência");
            }
        }
    }

    /** Os valores de {@code from} a {@code to} (inclusive), de {@code step} em {@code step}. */
    public static List<Double> range(double from, double to, double step) {
        if (!(step > 0) || to < from) {
            throw new IllegalArgumentException("intervalo inválido: de " + from + " a " + to + " com passo " + step);
        }
        List<Double> values = new ArrayList<>();
        int n = (int) Math.floor((to - from) / step + 1e-9);
        if (n > 10_000) {
            throw new IllegalArgumentException("valores demais: " + (n + 1));
        }
        for (int i = 0; i <= n; i++) {
            values.add(Math.round((from + i * step) * 1e9) / 1e9);
        }
        return values;
    }

    /**
     * Roda o lote.
     *
     * @param base o cenário de partida
     * @param extra para cada simulação, um destino a mais para todos os resultados (para guardá-los);
     *     null para só medir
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
        });
        return collector.measure();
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

    /** Guarda as saídas que as medidas usam e repassa tudo ao destino extra, se houver. */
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

    /** The spikes of a train that is not there: none. */
    private static final Object[] NO_SPIKES = {new int[0], new double[0]};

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
            if (m.function().coherence()) {
                Object[] a = spikes.getOrDefault(m.output(), NO_SPIKES);
                Object[] b = m.outputs().size() > 1 ? spikes.getOrDefault(m.outputs().get(1), NO_SPIKES) : NO_SPIKES;
                result[k] = m.ofTrains((int[]) a[0], (double[]) a[1], (int[]) b[0], (double[]) b[1]);
            } else if (m.function().spikes()) {
                Object[] s = spikes.get(m.output());
                // trem que não veio: nenhum disparo (o motor só grava trens com disparos)
                result[k] = s == null ? m.ofSpikes(new int[0], new double[0]) : m.ofSpikes((int[]) s[0], (double[]) s[1]);
            } else {
                double[][] s = series.get(m.output());
                if (s == null) {
                    throw new IllegalArgumentException("a simulação não tem a série " + m.output()
                            + " (medida " + m.name() + ")");
                }
                result[k] = m.ofSeries(s[0], s[1]);
            }
        }
        return result;
    }
}
