package br.remoto.core.protocol;

import br.remoto.core.model.signal.Modulation;
import br.remoto.core.scenario.Scenario;

import java.util.List;

/**
 * The ready batch protocols, on a scenario that already has what they vary.
 */
public final class Protocols {

    /** A protocol ready to run: the adjusted scenario and the batch. */
    public record Prepared(Scenario scenario, Sweep sweep) {
    }

    /** Default windows (ms after the start of the stimulus) of the M wave and of the H reflex. */
    public static final double[] M_WINDOW = {2, 20};
    public static final double[] H_WINDOW = {20, 50};

    private Protocols() {
    }

    /**
     * The recruitment curve of the H reflex and the M wave: the intensity (mA) of the stimulus of a
     * nerve varies, and each simulation measures the peak to peak of the EMG of the muscle in the
     * windows of the M wave and of the H reflex, and how many motoneurons fired in each. The nerve is
     * turned on, and the first pulse is that at the start of the stimulus (the START of the table
     * NERVE); if the nerve has no stimulus window (STOP up to START), it gets one of 5 ms: a single
     * pulse, at frequency 0. The simulation goes to the end of the H window plus 10 ms, if the scenario
     * is longer.
     *
     * @param mWindow window of the M wave (ms after the start of the stimulus); null for {@link #M_WINDOW}
     * @param hWindow window of the H reflex; null for {@link #H_WINDOW}
     */
    public static Prepared hmCurve(Scenario scenario, String nerve, String muscle, List<Double> intensities,
            double[] mWindow, double[] hWindow) {
        double[] m = mWindow != null ? mWindow : M_WINDOW;
        double[] h = hWindow != null ? hWindow : H_WINDOW;
        Scenario active = singlePulse(scenario, nerve);
        double t0 = start(active, nerve);
        if (active.durationMs() > t0 + h[1] + 10) {
            active = active.withDuration(t0 + h[1] + 10);
        }
        Sweep sweep = new Sweep(nerve(nerve, "PEAK"), intensities, responseMeasures(muscle, t0, m, h));
        return new Prepared(active, sweep);
    }

    /**
     * The conditioning of the H reflex: the test pulse stays where it is, on one nerve, and the
     * conditioning pulse, on the other, moves: what varies is the conditioning-test interval (CT, in ms,
     * counted backwards from the test pulse, as in the literature: 3 ms is the conditioning pulse 3 ms
     * before the test). Each simulation measures the peak to peak of the EMG of the muscle in the windows
     * of the M wave and of the H reflex of the test pulse, and how many motoneurons fired in each; the
     * table of the batch is the curve of the inhibition (or facilitation) of the H reflex by the
     * interval, and the column of the parameter is the CT itself.
     *
     * <p>It is the protocol of reciprocal Ia inhibition: the test on the posterior tibial nerve and the
     * conditioning on the common fibular one, which recruits the Ia afferents of the tibialis anterior
     * and, through the Ia interneurons, inhibits the motoneurons of the soleus. Both nerves are on, each
     * with a single pulse (frequency 0).
     *
     * @param intervals the CT intervals (ms); 0 is the conditioning pulse together with the test, and a
     *     negative value, after it
     * @param condPeak the intensity (mA) of the conditioning pulse; null keeps that of the scenario
     * @param mWindow window of the M wave (ms after the test pulse); null for {@link #M_WINDOW}
     * @param hWindow window of the H reflex; null for {@link #H_WINDOW}
     */
    public static Prepared conditioningTest(Scenario scenario, String testNerve, String condNerve, String muscle,
            Double condPeak, List<Double> intervals, double[] mWindow, double[] hWindow) {
        if (testNerve.equals(condNerve)) {
            throw new IllegalArgumentException("the nerve of the test and that of the conditioning are the same: " + testNerve);
        }
        double[] m = mWindow != null ? mWindow : M_WINDOW;
        double[] h = hWindow != null ? hWindow : H_WINDOW;
        Scenario active = singlePulse(scenario, testNerve);
        double t0 = start(active, testNerve);
        double longest = intervals.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double shortest = intervals.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        if (t0 - longest < 0) {
            throw new IllegalArgumentException("with the interval of " + longest + " ms the conditioning pulse would"
                    + " fall before the start of the simulation: delay the test pulse of the nerve " + testNerve
                    + ", which is at "
                    + t0 + " ms");
        }
        // the conditioning nerve: on, a single pulse at START, which is what varies, and the stimulus
        // window ends after the last possible pulse, so that the interval can be negative (the
        // conditioning pulse after the test)
        active = nerve(condNerve, "ACTIVE").apply(active, 1);
        active = nerve(condNerve, "FREQUENCY").apply(active, 0);
        active = nerve(condNerve, "STOP").apply(active, t0 + Math.max(5, 1 - shortest));
        if (condPeak != null) {
            active = nerve(condNerve, "PEAK").apply(active, condPeak);
        }
        if (active.durationMs() > t0 + h[1] + 10) {
            active = active.withDuration(t0 + h[1] + 10);
        }
        ScenarioParameter ct = ScenarioParameter.mapped("CT[ms]", nerve(condNerve, "START"), interval -> t0 - interval);
        Sweep sweep = new Sweep(ct, intervals, responseMeasures(muscle, t0, m, h));
        return new Prepared(active, sweep);
    }

    /** As medidas da resposta a um pulso em {@code t0}: a onda M e o reflexo H. */
    private static List<Measure> responseMeasures(String muscle, double t0, double[] m, double[] h) {
        // the raw EMG: the noise of the filtered one is a false M wave where no axon fires (issue #241)
        String emg = "emg-bruto-" + muscle;
        String spikes = "disparos-" + muscle;
        return List.of(
                new Measure("M_p2p[mV]", Measure.Function.P2P, emg, t0 + m[0], t0 + m[1]),
                new Measure("H_p2p[mV]", Measure.Function.P2P, emg, t0 + h[0], t0 + h[1]),
                new Measure("M_motoneuronios", Measure.Function.UNITS, spikes, t0 + m[0], t0 + m[1]),
                new Measure("H_motoneuronios", Measure.Function.UNITS, spikes, t0 + h[0], t0 + h[1]));
    }

    /** A column of the row of a nerve in the table NERVE. */
    private static ScenarioParameter nerve(String nerve, String column) {
        return ScenarioParameter.parse("NERVE:CD_NERVE=" + nerve + ":" + column);
    }

    /** The nerve on and with a stimulus window: without one (STOP up to START), it gets 5 ms. */
    private static Scenario singlePulse(Scenario scenario, String nerve) {
        Scenario active = nerve(nerve, "ACTIVE").apply(scenario, 1);
        double t0 = start(active, nerve);
        ScenarioParameter stop = nerve(nerve, "STOP");
        if (!(stop.read(active) instanceof Number s && s.doubleValue() > t0)) {
            active = stop.apply(active, t0 + 5);
        }
        return active;
    }

    /** The time of the first pulse of the nerve (ms). */
    private static double start(Scenario scenario, String nerve) {
        return nerve(nerve, "START").read(scenario) instanceof Number n ? n.doubleValue() : 0;
    }

    /**
     * Force variability: the mean interval (ms) of the axons of a descending tract varies, and each
     * simulation measures the mean, the standard deviation and the coefficient of variation of the
     * force of the muscle in a window, and how many motoneurons fired in it.
     *
     * <p>The value of the batch is the mean interval of the tract, wherever the scenario declares it
     * (see {@link #tractInterval}): a tract declared by a constant signal gets the interval in the
     * signal, and the column of the table of measures is the interval in both cases.
     *
     * @param from start of the window (ms); null for the middle of the simulation (after the transient)
     * @param to end of the window; null for the end of the simulation
     * @throws IllegalArgumentException when the tract has no single mean interval (its rate follows
     *     a signal over time)
     */
    public static Prepared forceVariability(Scenario scenario, String tract, String muscle, List<Double> isiMeans,
            Double from, Double to) {
        double a = from != null ? from : scenario.durationMs() / 2;
        double b = to != null ? to : scenario.durationMs();
        String force = "forca-" + muscle;
        List<Measure> measures = List.of(
                new Measure("forca_media", Measure.Function.MEAN, force, a, b),
                new Measure("forca_dp", Measure.Function.SD, force, a, b),
                new Measure("forca_cv", Measure.Function.CV, force, a, b),
                new Measure("motoneuronios", Measure.Function.UNITS, "disparos-" + muscle, a, b));
        TractInterval interval = tractInterval(scenario, tract);
        return new Prepared(interval.scenario(), new Sweep(interval.parameter(), isiMeans, measures));
    }

    /**
     * The mean interval (ms) of the axons of a descending tract as a parameter of a batch, and the
     * scenario ready for it.
     *
     * <p>A scenario declares the interval of a tract in one of two places, and the engine adds
     * them: the {@code MEAN} column of {@code NEURON_TYPE}, and a modulating signal in
     * {@code DESCENDING_COMMANDS}, on the rate (Hz) or on the interval (ms). A batch that only set
     * {@code MEAN} on a tract declared by a constant signal of 140 spikes/s would run 10.5 ms as
     * 140 + 95 spikes/s. So:
     * <ul>
     *   <li>without a signal, the parameter is {@code MEAN};</li>
     *   <li>with a constant signal, the parameter is the amplitude of the signal (1000 / interval
     *   when it is on the rate) and {@code MEAN} goes to 0: the tract fires at the interval of the
     *   batch, inside the window of the signal as before;</li>
     *   <li>with a signal of another shape and a {@code MEAN} above zero, the parameter is
     *   {@code MEAN}: the signal modulates around the interval of the batch;</li>
     *   <li>with a signal of another shape and no {@code MEAN}, the tract has no single interval,
     *   and the batch is refused.</li>
     * </ul>
     * In every case the parameter is named as the {@code MEAN} cell, which is what the column of
     * the table of measures shows.
     */
    static TractInterval tractInterval(Scenario scenario, String tract) {
        String keys = "CD_NUCLEUS=DT,CD_NEURON_TYPE=" + tract;
        ScenarioParameter mean = ScenarioParameter.parse("NEURON_TYPE:" + keys + ":MEAN");
        double base = mean.read(scenario) instanceof Number n ? n.doubleValue() : 0;
        Modulation.Shape shape = Modulation.Shape.of(String.valueOf(signalCell(scenario, keys, "CD_SIGNAL", "none")));
        if (shape == Modulation.Shape.NONE) {
            return new TractInterval(scenario, mean);
        }
        if (shape != Modulation.Shape.CONSTANT) {
            if (base > Modulation.T_TOLERANCE) {
                return new TractInterval(scenario, mean);
            }
            throw new IllegalArgumentException("the tract " + tract + " has no mean interval to vary: its rate"
                    + " follows the signal \"" + shape.code() + "\" over time (DESCENDING_COMMANDS)");
        }
        boolean onRate = "rate".equals(signalCell(scenario, keys, "MOD_TYPE", ""));
        ScenarioParameter amplitude = ScenarioParameter.parse("DESCENDING_COMMANDS:" + keys + ":AMP");
        ScenarioParameter interval = ScenarioParameter.mapped(mean.spec(), amplitude,
                isi -> onRate ? 1000 / isi : isi);
        return new TractInterval(mean.apply(scenario, 0), interval);
    }

    /** The mean interval of a tract as a parameter, and the scenario in which it is that interval. */
    record TractInterval(Scenario scenario, ScenarioParameter parameter) {
    }

    /** A cell of the row of a tract in DESCENDING_COMMANDS; {@code missing} when the tract has no row. */
    private static Object signalCell(Scenario scenario, String keys, String column, Object missing) {
        try {
            Object cell = ScenarioParameter.parse("DESCENDING_COMMANDS:" + keys + ":" + column).read(scenario);
            return cell != null ? cell : missing;
        } catch (IllegalArgumentException e) {
            return missing;
        }
    }
}
