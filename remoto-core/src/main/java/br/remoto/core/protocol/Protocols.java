package br.remoto.core.protocol;

import br.remoto.core.model.signal.Modulation;
import br.remoto.core.scenario.Scenario;

import java.util.List;

/**
 * Os protocolos em lote prontos, sobre um cenário que já tem o que eles variam.
 */
public final class Protocols {

    /** Um protocolo pronto para rodar: o cenário ajustado e o lote. */
    public record Prepared(Scenario scenario, Sweep sweep) {
    }

    /** Janelas padrão (ms depois do início do estímulo) da onda M e do reflexo H. */
    public static final double[] M_WINDOW = {2, 20};
    public static final double[] H_WINDOW = {20, 50};

    private Protocols() {
    }

    /**
     * A curva de recrutamento do reflexo H e da onda M: a intensidade (mA) do estímulo de um nervo
     * varia, e cada simulação mede o pico a pico do EMG do músculo nas janelas da onda M e do
     * reflexo H, e quantos motoneurônios dispararam em cada uma. O nervo é ativado, e o primeiro
     * pulso é o do início do estímulo (o START da tabela NERVE); se o nervo não tem janela de
     * estímulo (STOP até o START), ela passa a ter 5 ms: um pulso só, na frequência 0. A simulação
     * vai até o fim da janela do H, mais 10 ms, se o cenário for mais longo.
     *
     * @param mWindow janela da onda M (ms depois do início do estímulo); null para {@link #M_WINDOW}
     * @param hWindow janela do reflexo H; null para {@link #H_WINDOW}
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
     * O condicionamento do reflexo H: o pulso teste fica onde está, num nervo, e o pulso
     * condicionante, no outro, muda de lugar — o que varia é o intervalo condicionamento-teste
     * (CT, em ms, contado para trás a partir do pulso teste, como na literatura: 3 ms é o
     * condicionante 3 ms antes do teste). Cada simulação mede o pico a pico do EMG do músculo nas
     * janelas da onda M e do reflexo H do pulso teste, e quantos motoneurônios dispararam em cada
     * uma; a tabela do lote é a curva da inibição (ou da facilitação) do reflexo H pelo intervalo,
     * e a coluna do parâmetro é o próprio CT.
     *
     * <p>É o protocolo da inibição recíproca Ia: o teste no nervo tibial posterior e o
     * condicionante no fibular comum, que recruta as aferentes Ia do tibial anterior e, por meio
     * dos interneurônios Ia, inibe os motoneurônios do sóleo. Os dois nervos ficam ativos, cada
     * um com um pulso só (frequência 0).
     *
     * @param intervals os intervalos CT (ms); 0 é o condicionante junto com o teste, e um valor
     *     negativo, depois dele
     * @param condPeak a intensidade (mA) do pulso condicionante; null mantém a do cenário
     * @param mWindow janela da onda M (ms depois do pulso teste); null para {@link #M_WINDOW}
     * @param hWindow janela do reflexo H; null para {@link #H_WINDOW}
     */
    public static Prepared conditioningTest(Scenario scenario, String testNerve, String condNerve, String muscle,
            Double condPeak, List<Double> intervals, double[] mWindow, double[] hWindow) {
        if (testNerve.equals(condNerve)) {
            throw new IllegalArgumentException("o nervo do teste e o do condicionamento são o mesmo: " + testNerve);
        }
        double[] m = mWindow != null ? mWindow : M_WINDOW;
        double[] h = hWindow != null ? hWindow : H_WINDOW;
        Scenario active = singlePulse(scenario, testNerve);
        double t0 = start(active, testNerve);
        double longest = intervals.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double shortest = intervals.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        if (t0 - longest < 0) {
            throw new IllegalArgumentException("com o intervalo de " + longest + " ms o pulso condicionante cairia"
                    + " antes do início da simulação: adie o pulso teste do nervo " + testNerve + ", que está em "
                    + t0 + " ms");
        }
        // o condicionante: ativo, um pulso só no START, que é o que varia, e a janela de estímulo
        // acaba depois do último pulso possível, para o intervalo poder ser negativo (condicionante
        // depois do teste)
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
        String emg = "emg-" + muscle;
        String spikes = "disparos-" + muscle;
        return List.of(
                new Measure("M_p2p[mV]", Measure.Function.P2P, emg, t0 + m[0], t0 + m[1]),
                new Measure("H_p2p[mV]", Measure.Function.P2P, emg, t0 + h[0], t0 + h[1]),
                new Measure("M_motoneuronios", Measure.Function.UNITS, spikes, t0 + m[0], t0 + m[1]),
                new Measure("H_motoneuronios", Measure.Function.UNITS, spikes, t0 + h[0], t0 + h[1]));
    }

    /** Uma coluna da linha de um nervo na tabela NERVE. */
    private static ScenarioParameter nerve(String nerve, String column) {
        return ScenarioParameter.parse("NERVE:CD_NERVE=" + nerve + ":" + column);
    }

    /** O nervo ativo e com janela de estímulo: sem ela (STOP até o START), passa a ter 5 ms. */
    private static Scenario singlePulse(Scenario scenario, String nerve) {
        Scenario active = nerve(nerve, "ACTIVE").apply(scenario, 1);
        double t0 = start(active, nerve);
        ScenarioParameter stop = nerve(nerve, "STOP");
        if (!(stop.read(active) instanceof Number s && s.doubleValue() > t0)) {
            active = stop.apply(active, t0 + 5);
        }
        return active;
    }

    /** O instante do primeiro pulso do nervo (ms). */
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
            throw new IllegalArgumentException("o trato " + tract + " não tem um intervalo médio para variar: a taxa"
                    + " dele segue o sinal \"" + shape.code() + "\" ao longo do tempo (DESCENDING_COMMANDS)");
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
