package br.remoto.core.model.neuron;

import br.remoto.core.model.random.Gradient;

import java.util.Map;

/**
 * The persistent calcium current of the dendrite in the membrane of pulse channels (scenario setting
 * "persistentCalcium", issue #186): the one of the original tables and code, or the one of the rule of
 * Elias, Chaud and Kohn (2012).
 *
 * <p><b>Why there are two.</b> In the article the current starts a little below the threshold of the
 * spike: 5.20 mV below it in the first motoneuron and 4.00 mV in the last (note b of its Table 1). The
 * thresholds of the spike were later raised in the tables (Watanabe et al., 2013) and those of the
 * calcium were not, so the current starts at 0.2 to 0.4 of the firing threshold: in a slow ramp it is on
 * before the first spike and after the last one, and the pool shows no hysteresis. And above its
 * threshold the code of the original inverts the channel at every step or two, instead of leaving it
 * open.
 *
 * <p>With {@link #SUSTAINED} the threshold of the calcium comes from that of the spike, by the rule of
 * the article, in every type of motoneuron and every nucleus, and the current stays on while the soma is
 * above it. The two go together: a current that stays on with the thresholds of the tables does not let
 * the pool stop firing.
 *
 * <p>A scenario without the setting has {@link #ORIGINAL}; a new one is written with {@link #SUSTAINED}
 * ({@code NewScenario}, issue #222), as the public ones with this membrane are (issue #226).
 */
public enum PersistentCalcium {

    /** The threshold of the tables, and the channel inverted at each step above it. */
    ORIGINAL("original"),
    /** The threshold from that of the spike, and the channel open while the soma is above it. */
    SUSTAINED("sustained");

    /**
     * How far below the threshold of the spike that of the calcium is, in the first and the last
     * motoneuron of each type (mV). The two public scenarios whose tables follow the rule of the
     * article give them (legacy-command-20-hz and legacy-command-20-hz-modulated: spike 10.5, 18, 19.3
     * and 20.9 mV; calcium 5.3, 13.6, 15.1 and 16.9 mV).
     */
    private static final Map<String, double[]> BELOW_THE_SPIKE = Map.of(
            "S", new double[] {5.2, 4.4},
            "FR", new double[] {4.4, 4.2},
            "FF", new double[] {4.2, 4.0});

    private final String code;

    PersistentCalcium(String code) {
        this.code = code;
    }

    /** The value in the scenario. */
    public String code() {
        return code;
    }

    /** The one with this code, or null. */
    public static PersistentCalcium of(String code) {
        for (PersistentCalcium p : values()) {
            if (p.code.equals(code)) {
                return p;
            }
        }
        return null;
    }

    /**
     * The threshold of the calcium current by the rule of the article (mV above rest).
     *
     * @param firing threshold of the spike of the motoneuron (mV above rest)
     * @param type   "S", "FR" or "FF"
     * @param bias   place of the motoneuron in its type, from 0 (the first) to 1 (the last)
     */
    public static double threshold(double firing, String type, double bias) {
        double[] below = BELOW_THE_SPIKE.get(type);
        if (below == null) {
            throw new IllegalArgumentException("unknown type of motoneuron: " + type);
        }
        return firing - Gradient.linear(below[0], below[1], bias);
    }
}
