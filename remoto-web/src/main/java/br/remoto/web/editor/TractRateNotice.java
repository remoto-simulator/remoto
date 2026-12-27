package br.remoto.web.editor;

import br.remoto.core.model.signal.Modulation;
import br.remoto.core.simulation.setup.NeuronVO;

import java.util.Set;

/**
 * A descending tract whose axons the scenario asks to fire faster than any descending neuron is known to sustain
 * (issue #230; section 26.4 of the model notes). The notice is on the screen Descending Commands and stops nothing: most
 * scenarios with a strong contraction are above the limit, and go on running.
 *
 * @param tract the name of the tract, as the screen gives it
 * @param rate  the highest mean rate of each axon over {@link #WINDOW_MS}, in spikes/s
 */
public record TractRateNotice(String tract, long rate) {

    /** The most that a descending axon sustains, in spikes/s (section 26.4). */
    public static final int LIMIT = 100;
    /** A rate held for less than this is a burst, for which the limit is higher. */
    static final int WINDOW_MS = 100;
    /** The shortest mean interval of the generator, in ms. */
    private static final double MIN_INTERVAL = 0.5;
    /** The six tracts of the original; the axon that stimulates one motoneuron is not a descending one. */
    private static final Set<String> TRACTS = Set.of("CM_ext", "CM_flex", "RBE_ext", "RBE_flex", "RBI_ext", "RBI_flex");

    /** The notice of a tract, or null when it is off, below the limit, or fires imported trains instead of its command. */
    static TractRateNotice of(NeuronVO tract, double durationMs) {
        if (!tract.isActive() || tract.getQuantity() == 0 || tract.hasSpikeTrains() || !TRACTS.contains(tract.getType())) {
            return null;
        }
        long rate = Math.round(highestRate(tract, durationMs));
        return rate > LIMIT ? new TractRateNotice(LegacyScreens.tractLabel(tract), rate) : null;
    }

    /** The highest mean rate that the command asks of each axon over {@link #WINDOW_MS}, in spikes/s. */
    static double highestRate(NeuronVO tract, double durationMs) {
        Modulation signal = signal(tract);
        boolean addsToTheRate = "rate".equals(tract.getModType());
        int steps = (int) Math.max(1, Math.ceil(durationMs));
        double[] last = new double[Math.min(WINDOW_MS, steps)];
        double sum = 0;
        double highest = 0;
        for (int t = 0; t < steps; t++) {
            double rate = rate(tract.getMean(), signal, addsToTheRate, t + 0.5);
            sum += rate - last[t % last.length];
            last[t % last.length] = rate;
            if (t >= last.length - 1) {
                highest = Math.max(highest, sum / last.length);
            }
        }
        return highest;
    }

    /** The rate at a time, in spikes/s, by the rules of {@code TractSpikeGenerator}. */
    private static double rate(double mean, Modulation signal, boolean addsToTheRate, double time) {
        boolean noMean = mean <= Modulation.T_TOLERANCE;
        if (noMean && (time <= signal.tini() || time >= signal.tfin() + Modulation.T_TOLERANCE)) {
            return 0;       // without a mean interval the tract fires only inside the window of its signal
        }
        double value = signal.value(time);
        if (addsToTheRate) {
            return Math.min(1000 / MIN_INTERVAL, Math.max(0, value + (noMean ? 0 : 1000 / mean)));
        }
        return 1000 / Math.max(MIN_INTERVAL, mean + value);
    }

    /** The signal of the tract. A drawn one is replaced by its mean, so that showing the page draws nothing. */
    private static Modulation signal(NeuronVO tract) {
        Modulation.Shape shape = Modulation.Shape.of(tract.getCdSignal());
        double amp = tract.getAmp();
        if (shape == Modulation.Shape.SERIES && tract.getRateSeriesPoints() != null) {
            return Modulation.series(tract.getRateSeriesPoints());
        }
        if (shape == Modulation.Shape.RANDOM) {
            shape = Modulation.Shape.CONSTANT;
            amp /= 2;
        } else if (shape == Modulation.Shape.STOCHASTIC_GAMMA) {
            shape = Modulation.Shape.CONSTANT;
            amp *= tract.getWidth();
        } else if (shape == Modulation.Shape.SERIES || shape == Modulation.Shape.UNDEFINED) {
            shape = Modulation.Shape.NONE;
        }
        return new Modulation(shape, tract.getIni(), tract.getFin(), amp, tract.getFreq(), tract.getWidth(), tract.getDelay(),
                tract.getModFreq(), tract.getModFactor());
    }
}
