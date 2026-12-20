package br.remoto.core.model.neuron;

import java.util.Random;

/**
 * The fluctuation of the threshold of one axon from one stimulus to the next (issue #127): at each
 * stimulus the threshold is {@code T · (1 + spread · z)}, with {@code T} the threshold of the axon
 * and {@code z} a standard normal draw of a generator of its own. The same stimulus then fires an
 * axon near its threshold at some times and not at others, the alternation that the estimates of the
 * number of motor units meet in a person.
 *
 * <p>Hales, Lin and Bostock (2004, J Physiol 559:953) measured it in single human motor axons of nine
 * people, with 0.1 ms pulses every 0.5 s: the probability of a response against the intensity
 * was always a cumulative Gaussian, whose coefficient of variation, the relative spread, was 1.65 ±
 * 0.26% (mean ± SD of the nine, from 1.29 to 2.12%). They followed the slow drift of the threshold and
 * took it out. Here successive draws are independent, and the spread is the same for every axon and
 * at every width of the pulse; they did not measure sensory axons.
 */
public final class ThresholdFluctuation {

    /** The relative spread of human motor axons (Hales et al., 2004): the reference, not a default. */
    public static final double HALES_2004 = 0.0165;

    /** The threshold never falls below this fraction of itself. */
    private static final double FLOOR = 0.01;

    private final double spread;
    private final Random draws;
    private int stimulus;
    private double factor = 1;

    /**
     * @param spread the coefficient of variation of the threshold, from 0 (exclusive) on
     * @param draws the generator of this axon
     */
    public ThresholdFluctuation(double spread, Random draws) {
        if (!(spread > 0) || draws == null) {
            throw new IllegalArgumentException("the fluctuation of the threshold needs a spread above zero and a generator: " + spread);
        }
        this.spread = spread;
        this.draws = draws;
    }

    /**
     * The intensity of the stimulus as this axon meets it: {@code intensity} over the factor of its
     * threshold at this stimulus.
     *
     * @param stimulus the number of the stimulus, from 1 on; a new one draws a new threshold
     */
    public double seen(double intensity, int stimulus) {
        if (stimulus != this.stimulus) {
            this.stimulus = stimulus;
            factor = Math.max(FLOOR, 1 + spread * draws.nextGaussian());
        }
        return intensity / factor;
    }
}
