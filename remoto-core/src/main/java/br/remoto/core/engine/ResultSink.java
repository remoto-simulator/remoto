package br.remoto.core.engine;

import java.util.List;

/** Where the results of a run go (files, memory, tests...). */
public interface ResultSink {

    /** A sampled time series, for example a muscle force or an EMG. */
    void series(String name, String unit, double[] timeMs, double[] values);

    /** Trem de disparos: o i-ésimo disparo ocorreu na unidade {@code units[i]} no instante {@code timeMs[i]}. */
    void spikes(String name, int[] units, double[] timeMs);

    /**
     * A table with named columns, all of the same size: properties of neurons and motor units,
     * signals of a neuron over time, the catalogue of the results. A sink that does not store tables
     * can ignore them.
     */
    default void table(String name, List<Column> columns) {
    }

    /**
     * A column of a {@link #table table}: numbers, integers or texts.
     *
     * @param name    the name of the column, with the unit in brackets if there is one, as in the series
     * @param numbers the numeric values; null in a column of texts
     * @param texts   the text values; null in a numeric column
     * @param integer whether the numbers are integers (written without decimals)
     */
    record Column(String name, double[] numbers, String[] texts, boolean integer) {

        public Column {
            if ((numbers == null) == (texts == null)) {
                throw new IllegalArgumentException("column " + name + ": numbers or texts, one of the two");
            }
        }

        public static Column numbers(String name, double[] values) {
            return new Column(name, values, null, false);
        }

        public static Column integers(String name, int[] values) {
            double[] numbers = new double[values.length];
            for (int i = 0; i < values.length; i++) {
                numbers[i] = values[i];
            }
            return new Column(name, numbers, null, true);
        }

        public static Column texts(String name, String[] values) {
            return new Column(name, null, values, false);
        }

        public int size() {
            return numbers != null ? numbers.length : texts.length;
        }

        /** The value of row {@code i} as CSV text. */
        public String cell(int i) {
            if (texts != null) {
                return texts[i] == null ? "" : texts[i];
            }
            double v = numbers[i];
            return integer && v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
        }
    }
}
