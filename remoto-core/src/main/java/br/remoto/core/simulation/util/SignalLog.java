package br.remoto.core.simulation.util;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Samples of several observables in one list, in the order they were taken: what a stored neuron
 * records at each step ({@code Vs}, {@code Vd}, the conductances, the injected current) and what
 * a muscle records for each stored motor unit.
 *
 * <p>It replaces the {@code ArrayList} of {@link Signal} these stores used, which held one object
 * per sample: about 290 objects per step in a position task, 175 million in 30 s, most of the
 * 6.5 GB that such a run needed. Here a sample is a row of an {@code int} (the observable, from a
 * small dictionary) and two {@code double} (value and instant), kept in the blocks of
 * {@code SampleRows}, which go to the file of the run when a {@link SpillScope} is open.
 *
 * <p>It is still a {@code List<Signal>}, so that the readers ({@code LegacyResults}, the muscle's
 * {@code getMotorUnitForceStore}) do not change: the {@link Signal} is made when a row is read,
 * with exactly the type, value and instant that were added.
 *
 * <p>Not synchronized: each log belongs to one element of the model and is written by the thread
 * that updates it.
 */
public final class SignalLog extends AbstractList<Signal> {

    private final SampleRows rows;
    private final List<String> types = new ArrayList<>();
    private final Map<String, Integer> codes = new HashMap<>();

    /** A log of the signals of a neuron. */
    public SignalLog() {
        this(SpillScope.Kind.MEMBRANE);
    }

    /** @param kind what the log holds, for a run that does not save it */
    public SignalLog(SpillScope.Kind kind) {
        rows = new SampleRows(true, kind);
    }

    /** Appends a sample without creating an object. */
    public void add(String type, double value, double time) {
        Integer code = codes.get(type);
        if (code == null) {
            code = types.size();
            types.add(type);
            codes.put(type, code);
        }
        rows.add(code, value, time);
    }

    @Override
    public boolean add(Signal s) {
        add(s.getType(), s.getValue(), s.getTime());
        return true;
    }

    @Override
    public Signal get(int i) {
        return new Signal(types.get(rows.key(i)), rows.first(i), rows.second(i));
    }

    @Override
    public int size() {
        return rows.size();
    }

    @Override
    public void clear() {
        rows.clear();
    }

    /** Whether the full blocks go to the file of a run (a {@link SpillScope} was open). */
    public boolean spills() {
        return rows.spills();
    }
}
