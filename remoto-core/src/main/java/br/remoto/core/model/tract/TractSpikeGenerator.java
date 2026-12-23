package br.remoto.core.model.tract;

import br.remoto.core.model.random.Draws;
import br.remoto.core.model.random.Rng;
import br.remoto.core.model.signal.Modulation;

/**
 * The spikes of a descending tract or of a noise source: a Poisson process, a gamma process of any
 * positive order (it integrates the rate up to a drawn threshold; a fractional order has been a gamma
 * process of that order since engine {@code gam1}) or Gaussian intervals, with the mean modulated by
 * a signal. When the signal adds to the rate, a sum that goes negative gets the interval of a rate of
 * zero, 2000 ms, since engine {@code rate1}; before, it gave 0.5 ms, the 2 kHz ceiling.
 *
 * <p>Faithful to the original ReMoto, including where it surprises:
 * <ul>
 *   <li>the threshold of the gamma process is drawn at every {@link #reset()}, whatever the
 *   distribution, and the integral of the rate does not go back to zero at the reset;</li>
 *   <li>the reset records an initial spike in the terminal train (at 0 or at the start of the
 *   signal) also in the Poisson and gamma processes, although that spike does not reach the
 *   synapses;</li>
 *   <li>with Gaussian intervals, the train receives the next spike already drawn, and the reset
 *   draws the first interval twice when it passes the start of the signal.</li>
 * </ul>
 */
public final class TractSpikeGenerator {

    /** Initial value of the next spike (ms), the T_MAX of the original. */
    static final double T_MAX = 1000000;

    /** Upper bound of the mean interval (ms) when the signal modulates the rate. */
    private static final double MAX_MEAN = 2000;

    /** Lower bound of the mean interval (ms): at most 2 kHz. */
    private static final double MIN_MEAN = 0.5;

    /** The distributions of the intervals, by their codes in the configuration. */
    public enum Distribution {
        POISSON("P"),
        GAMMA("Gm"),
        GAUSSIAN("G"),
        /** Unknown code: the tract does not fire, but the reset records the initial spike. */
        OTHER(null);

        private final String code;

        Distribution(String code) {
            this.code = code;
        }

        /** The code of this distribution in the configuration; null for {@link #OTHER}. */
        public String code() {
            return code;
        }

        /** The distribution of a code of the configuration; the code must not be null. */
        public static Distribution of(String code) {
            if (code == null) {
                throw new NullPointerException("the distribution of the tract is null");
            }
            for (Distribution d : values()) {
                if (code.equals(d.code)) {
                    return d;
                }
            }
            return OTHER;
        }
    }

    /** Where the spikes of the tract go. */
    public interface Output {

        /** The tract fired at {@code t}: the spike goes on to the synapses. */
        void fire(double t);

        /** Records {@code t} in the terminal train, which goes to the outputs. */
        void record(double t);

        /** Undoes the first record of the train. */
        void unrecordFirst();

        /** The mean interval (ms) the generator used at {@code t}, with the modulation of the signal. */
        default void mean(double t, double mean) {
        }
    }

    private final Distribution distribution;
    private final double mean;
    private final double std;
    private final Modulation signal;
    private final boolean modulatesRate;
    private final double integrationStep;
    private final Output output;
    /** The order of the gamma process over time ({@code t0, order0, t1, order1...}), or null. */
    private final double[] orderSeries;

    private double tTerminalSpike;
    private boolean lastSpike;
    private double thres;
    private double yInt = 0;

    /**
     * @param mean mean interval between spikes (ms); up to {@link Modulation#T_TOLERANCE}, the tract
     *     fires only inside the window of the signal
     * @param std standard deviation of the Gaussian interval (ms); in the gamma process, the order
     * @param signal the signal that modulates the mean
     * @param modulatesRate whether the signal adds to the rate (Hz) instead of to the interval (ms)
     * @param step integration step (ms)
     */
    public TractSpikeGenerator(Distribution distribution, double mean, double std, Modulation signal,
            boolean modulatesRate, double step, Output output) {
        this(distribution, mean, std, signal, modulatesRate, step, output, null);
    }

    /**
     * A generator whose gamma order changes over time, as the descending command of ReMoto_AIDP
     * (scenario settings "tractOrderSeries", issue #89): there {@code ForceTask.f90} and
     * {@code PositionTask.f90} pass the tract order 10 for the first 2 s and 1 or 7 afterwards, and
     * {@code PointProcessGenerator.f90} draws the threshold of the next spike with the order of the
     * step in which the tract fires. Here too: each order holds from its time until the next one,
     * {@code std} holds before the first, and a threshold drawn before a change keeps the order it
     * was drawn with. The threshold of the reset takes the order at time 0 (the Fortran draws its
     * first one with order 1, which changes one interval per fibre). Outside the gamma process the
     * series has no effect.
     *
     * @param orderSeries the pairs {@code t (ms), order}, with times that do not go back, or null
     */
    public TractSpikeGenerator(Distribution distribution, double mean, double std, Modulation signal,
            boolean modulatesRate, double step, Output output, double[] orderSeries) {
        if (distribution == null || signal == null || output == null) {
            throw new IllegalArgumentException("the distribution, the signal and the output are required");
        }
        this.distribution = distribution;
        this.mean = mean;
        this.std = std;
        this.signal = signal;
        this.modulatesRate = modulatesRate;
        this.integrationStep = step;
        this.output = output;
        this.orderSeries = orderSeries == null ? null : orderSeries.clone();
    }

    /** The order of the gamma process at {@code t}: that of the last time not after it, or {@code std}. */
    double orderAt(double t) {
        double order = std;
        if (orderSeries != null) {
            for (int i = 0; i < orderSeries.length && orderSeries[i] <= t; i += 2) {
                order = orderSeries[i + 1];
            }
        }
        return order;
    }

    /** Goes back to the start of the simulation: draws the threshold and the first spike. */
    public void reset() {
        // Only the gamma process reads the threshold, but its draws have always been taken here for
        // every distribution, and the random sequence of a scenario depends on them. Outside the
        // gamma process the Std is not an order (in the Gaussian tract it is the standard deviation
        // of the interval, a fractional number in the noise of the Renshaw cells), so the draw stays
        // the one of before engine gam1, the whole part alone. The references of the public
        // scenarios with Renshaw noise fail without this.
        double order = orderAt(0);
        thres = distribution == Distribution.GAMMA
                ? Draws.gamma(1 / order, order)
                : Draws.gamma(1 / std, StrictMath.floor(std));

        tTerminalSpike = T_MAX;
        lastSpike = false;

        if (mean > Modulation.T_TOLERANCE) {
            // the first spike after t = 0; if it passes the start of the signal, draw again from
            // there
            tTerminalSpike = 0;
            addSpike(0);

            if (tTerminalSpike > signal.tini()) {
                output.unrecordFirst();

                tTerminalSpike = signal.tini();
                addSpike(signal.tini());
            }
        } else {
            tTerminalSpike = signal.tini();
            addSpike(signal.tini());
        }
    }

    /** Advances one step from {@code t}. */
    public void step(double t) {
        switch (distribution) {
            case POISSON -> poisson(t);
            case GAMMA -> gamma(t);
            case GAUSSIAN -> gaussian(t);
            case OTHER -> {
            }
        }
    }

    private void poisson(double t) {
        double instantMean = meanValue(t);
        output.mean(t, instantMean);
        double lambda = 1000 / instantMean;

        if (canFire(t)) {
            double probability = lambda * integrationStep / 1000;
            double aux = Rng.random();

            if (aux <= probability) {
                output.fire(t);
                tTerminalSpike = t;
                output.record(tTerminalSpike);
            }
        }
    }

    private void gamma(double t) {
        double instantMean = meanValue(t);
        output.mean(t, instantMean);
        double lambda = 1000 / instantMean;

        if (canFire(t)) {
            yInt = yInt + (lambda * (integrationStep / 1000));

            if (yInt >= thres) {
                tTerminalSpike = t;
                output.fire(t);
                yInt = 0;
                double order = orderAt(t);
                thres = Draws.gamma(1 / order, order);
                output.record(tTerminalSpike);
            }
        }
    }

    private void gaussian(double t) {
        if (t > tTerminalSpike && !lastSpike) {
            output.fire(t);

            if (canFire(t)) {
                addSpike(t);
            } else {
                lastSpike = true;
            }
        }
    }

    // with a positive mean, always; without one, only inside the open window of the signal
    private boolean canFire(double t) {
        return mean > Modulation.T_TOLERANCE
                || (t > signal.tini() && t < signal.tfin() + Modulation.T_TOLERANCE);
    }

    // draws the next Gaussian interval and records the next spike
    private void addSpike(double t) {
        double instantMean = meanValue(t);
        output.mean(t, instantMean);

        if (distribution == Distribution.GAUSSIAN) {
            tTerminalSpike += Draws.gaussian(instantMean, std);
        }

        if (instantMean < integrationStep && tTerminalSpike > signal.tfin()) {
            lastSpike = true;
            return;
        }

        output.record(tTerminalSpike);
    }

    /** Mean interval between spikes (ms) at {@code time}, with the modulation of the signal. */
    public double meanValue(double time) {
        double ret = mean;

        double modulationValue = signal.value(time);

        if (modulatesRate) {
            if (mean > integrationStep) {
                modulationValue += 1000 / mean; // [Hz]
            }

            // A negative rate gets the interval of a rate of zero (engine rate1). The original took
            // 1000 / rate below -step as well: a negative interval, which the floor below turned
            // into 0.5 ms, so the tract fired at 2 kHz while its rate was negative.
            if (modulationValue > integrationStep) {
                ret = 1000 / modulationValue;
                if (ret > MAX_MEAN) {
                    ret = MAX_MEAN;
                }
            } else {
                ret = MAX_MEAN;
            }
        } else {
            ret += modulationValue;
        }

        if (ret < MIN_MEAN) {
            ret = MIN_MEAN;
        }

        return ret;
    }

    /** The next spike (Gaussian) or the last one (Poisson and gamma), in ms. */
    public double tTerminalSpike() {
        return tTerminalSpike;
    }

    public Distribution distribution() {
        return distribution;
    }

    public double mean() {
        return mean;
    }

    public double std() {
        return std;
    }

    public Modulation signal() {
        return signal;
    }
}
