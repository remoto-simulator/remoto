package br.remoto.core.simulation.util;

import java.util.AbstractList;

/**
 * Série amostrada de um único observável, guardada como dois vetores primitivos.
 *
 * <p>Substitui a lista de objetos {@link Signal} que o amostrador usava: cada amostra custava
 * um objeto na heap (cabeçalho, referência para o rótulo e dois {@code double}), cerca de 48
 * bytes, contra os 16 bytes de dois {@code double} em vetores paralelos. Numa simulação de 30 s
 * com passo de 0,05 ms são 600 mil amostras por série, e o cenário
 * {@code legacy-position-task-ia} chegava a 9,8 GB de memória viva por causa disso.
 *
 * <p>Continua sendo uma {@code List<Signal>} para que os leitores — {@code LegacyResults} e
 * {@code LegacyOutputs}, que percorrem a lista e testam {@code instanceof Signal} — não mudem.
 * O {@link Signal} é criado na leitura e morre logo em seguida, o que é barato: vive na geração
 * jovem e some na primeira coleta. Os valores devolvidos são exatamente os que foram guardados,
 * então o resultado da simulação não muda em um bit.
 *
 * <p>The samples are kept in blocks ({@code SampleRows}): with a
 * {@link SpillScope} open when the series is created, the full blocks go to the file of the run
 * instead of staying in memory, and the memory of a series no longer grows with the duration. Every
 * series of this class is of the mechanics ({@link SpillScope.Kind#MECHANICS}), and takes no sample in a
 * run that does not save it.
 *
 * <p>Não é sincronizada: cada série pertence a um elemento do modelo e é escrita pela thread que
 * o atualiza, como a lista que ela substitui.
 */
public final class DoubleSeries extends AbstractList<Signal> {

    /** Rótulo da série, repassado a cada {@link Signal} materializado na leitura. */
    private final String type;

    /** Instants in the first column, values in the second. */
    private final SampleRows rows = new SampleRows(false, SpillScope.Kind.MECHANICS);

    public DoubleSeries() {
        this("");
    }

    public DoubleSeries(String type) {
        this.type = type == null ? "" : type;
    }

    /** Acrescenta uma amostra, sem criar objeto. */
    public void add(double time, double value) {
        rows.add(0, time, value);
    }

    /** Os instantes guardados, numa cópia do tamanho exato. */
    public double[] times() {
        return rows.column(false);
    }

    /** Os valores guardados, numa cópia do tamanho exato. */
    public double[] values() {
        return rows.column(true);
    }

    public double time(int i) {
        return rows.first(i);
    }

    public double value(int i) {
        return rows.second(i);
    }

    @Override
    public Signal get(int i) {
        return new Signal(type, rows.second(i), rows.first(i));
    }

    @Override
    public int size() {
        return rows.size();
    }

    @Override
    public void clear() {
        rows.clear();
    }
}
