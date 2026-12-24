package br.remoto.core.model.stimulus;

import br.remoto.core.model.signal.Modulation;

/**
 * Electrical stimulation of a nerve: pulses of {@code pulseWidth} ms ({@link #PULSE_WIDTH} in the
 * original, which did not let it change) between {@code tini} and {@code tfin}, with the period
 * modulated by a signal, and optionally a second train of pulses (paired) that starts
 * {@code delayPaired} ms later. The intensity of each step goes to the axons of the motoneurons and of
 * the afferent fibres of the nerve.
 *
 * <p>Faithful to the original ReMoto: the signal adds to the frequency (the period is
 * {@code 1000/(freq + signal)}); the main train advances one period whenever the time is one period or
 * more past the start of the last pulse, and the pulse lasts while the time is within
 * {@code pulseWidth} of that start, both ends included; the paired train is computed from the cycles
 * since its own start.
 *
 * <p>Under that rule the pulses of a train last a different number of steps (issue #156): a 1 ms
 * pulse that starts on the grid of the step lasts 21 steps of 0.05 ms, both ends included, and one
 * that starts between two steps, 20, as every pulse but the first of a train of 0.3 Hz. When a signal
 * changes the period, or the train resumes after a silence, the start can come late by more than a
 * step and the pulse is shorter still. {@link PulseSteps} chooses one duration for every pulse.
 */
public final class NerveStimulation {

    /** How many steps each pulse lasts. */
    public enum PulseSteps {
        /** The rule of the original: the steps within {@code pulseWidth} of the start, both ends included. */
        ORIGINAL("original"),
        /**
         * Every pulse, the paired ones included, lasts the steps of the first pulse of the train under
         * the rule of the original: 21 of 0.05 ms for 1 ms, on the grid.
         */
        FIRST("first"),
        /** Every pulse, the paired ones included, lasts {@code round(pulseWidth / step)} steps, at least one. */
        WIDTH("width");

        private final String code;

        PulseSteps(String code) {
            this.code = code;
        }

        /** The value of this choice in the settings of a scenario. */
        public String code() {
            return code;
        }

        /** The choice of a value of the settings; null when there is none with that value. */
        public static PulseSteps of(String code) {
            for (PulseSteps choice : values()) {
                if (choice.code.equals(code)) {
                    return choice;
                }
            }
            return null;
        }
    }

    /** A time this close to the start of a paired pulse (ms) is at it: the rounding of {@code i · step}. */
    private static final double ROUNDING = 1e-6;

    /** Duration of a pulse (ms), the pulseWidth of the original. */
    public static final double PULSE_WIDTH = 1.0;

    /** The T_MAX of the original (ms): below 1000/T_MAX, the frequency is zero. */
    private static final double T_MAX = 1000000;

    private final double tini;
    private final double tfin;
    private final double amp;
    private final double freq;
    private final Modulation signal;

    private final boolean paired;
    private final double delayPaired;
    private final double ampPaired;
    private final double freqPaired;
    private final double pulseWidth;

    /** The steps of every pulse, or 0 for the rule of the original. */
    private final int pulseSteps;

    private double start;
    private double period;
    private double intensity;
    private int stimuli;

    // with the same steps for every pulse: whether the train has begun, the last cycle of the paired
    // train, and the steps that the pulse under way of each train still has
    private boolean begun;
    private int lastCycle = -1;
    private int stepsLeft;
    private int stepsLeftPaired;

    /**
     * @param freq frequency of the pulses (Hz); below 1000/T_MAX it becomes 0, and above 1000/step, one
     *     pulse per step
     * @param signal the signal added to the frequency
     * @param freqPaired frequency of the paired train (Hz); below 1000/T_MAX, that of the main train
     * @param step integration step (ms)
     */
    public NerveStimulation(double tini, double tfin, double amp, double freq, Modulation signal,
            boolean paired, double delayPaired, double ampPaired, double freqPaired, double step) {
        this(tini, tfin, amp, freq, signal, paired, delayPaired, ampPaired, freqPaired, step, PULSE_WIDTH);
    }

    /**
     * @param pulseWidth duration of each pulse (ms), greater than zero; the original used
     *     {@link #PULSE_WIDTH}
     */
    public NerveStimulation(double tini, double tfin, double amp, double freq, Modulation signal,
            boolean paired, double delayPaired, double ampPaired, double freqPaired, double step,
            double pulseWidth) {
        this(tini, tfin, amp, freq, signal, paired, delayPaired, ampPaired, freqPaired, step, pulseWidth,
                PulseSteps.ORIGINAL);
    }

    /**
     * @param steps how many steps each pulse lasts; with the same number for every pulse, one that
     *     starts by {@code tfin} lasts whole, and the rule of the original cuts it there
     */
    public NerveStimulation(double tini, double tfin, double amp, double freq, Modulation signal,
            boolean paired, double delayPaired, double ampPaired, double freqPaired, double step,
            double pulseWidth, PulseSteps steps) {
        if (signal == null) {
            throw new IllegalArgumentException("the signal of the nerve is required");
        }
        if (freq < 1000 / T_MAX) {
            freq = 0;
        } else if (freq > 1000 / step) {
            freq = 1000 / step;
        }
        if (freqPaired < 1000 / T_MAX) {
            freqPaired = freq;
        }

        this.tini = tini;
        this.tfin = tfin;
        this.amp = amp;
        this.freq = freq;
        this.signal = signal;
        this.paired = paired;
        this.delayPaired = delayPaired;
        this.ampPaired = ampPaired;
        this.freqPaired = freqPaired;
        if (!(pulseWidth > 0)) {
            throw new IllegalArgumentException("the duration of the pulse has to be greater than zero: " + pulseWidth);
        }
        this.pulseWidth = pulseWidth;
        this.start = tini;
        this.pulseSteps = switch (steps) {
            case ORIGINAL -> 0;
            case FIRST -> stepsOfTheFirst(tini, pulseWidth, step);
            case WIDTH -> (int) Math.max(1, Math.round(pulseWidth / step));
        };
    }

    /** The steps {@code t = i · step} of the first pulse under the rule of the original. */
    private static int stepsOfTheFirst(double tini, double pulseWidth, double step) {
        long i = Math.max(0, (long) Math.floor(tini / step) - 1);
        while (i * step < tini) {
            i++;
        }
        int steps = 0;
        while (Math.abs((i + steps) * step - tini) <= pulseWidth) {
            steps++;
        }
        return Math.max(1, steps);
    }

    /** Computes the intensity of the stimulus at {@code t}. */
    public void step(double t) {
        double before = intensity;
        if (pulseSteps > 0) {
            stepEqualPulses(t);
        } else {
            stepOriginal(t);
        }
        if (intensity > before) {
            stimuli++;
        }
    }

    private void stepOriginal(double t) {
        intensity = 0;

        if (t < tini || t > tfin) {
            return;
        }

        period = 1000.0 / (freq + signal.value(t));

        if (Math.abs(t - start) >= period) {
            start = start + period;
        }

        if (Math.abs(t - start) <= pulseWidth) {
            intensity = amp;
        }

        if (paired) {
            stepPaired(t);
        }
    }

    /**
     * The same trains with {@link #pulseSteps} steps in every pulse. The main train advances by the rule
     * of the original, so a pulse starts at the step where the original starts it; a paired pulse starts
     * at the first step at its start or after it.
     */
    private void stepEqualPulses(double t) {
        if (t >= tini && t <= tfin) {
            period = 1000.0 / (freq + signal.value(t));

            boolean starts = !begun;
            begun = true;
            if (Math.abs(t - start) >= period) {
                start = start + period;
                starts = true;
            }
            // a train that resumes after a silence catches up one period a step: the pulses left behind
            // by more than their width are not given, as in the original
            if (starts && Math.abs(t - start) <= pulseWidth) {
                stepsLeft = pulseSteps;
            }
            if (paired) {
                startPaired(t);
            }
        }

        intensity = 0;
        if (stepsLeft > 0) {
            stepsLeft--;
            intensity = amp;
        }
        if (stepsLeftPaired > 0) {
            stepsLeftPaired--;
            intensity += ampPaired;
        }
    }

    private void startPaired(double t) {
        double elapsed = t - (tini + delayPaired) + ROUNDING;
        if (elapsed < 0) {
            return;
        }
        int cycle = (int) (elapsed * freqPaired / 1000.0);
        if (cycle != lastCycle) {
            lastCycle = cycle;
            stepsLeftPaired = pulseSteps;
        }
    }

    private void stepPaired(double t) {
        double tIniPaired = tini + delayPaired;

        if (t < tIniPaired || t > tfin) {
            return;
        }

        double periodPaired = 1000.0 / freqPaired;
        int cycle = (int) ((t - tIniPaired) / periodPaired);
        // with a single pulse the period is infinite, and 0 · ∞ is not a number (issue #201)
        double startPaired = cycle == 0 ? tIniPaired : tIniPaired + cycle * periodPaired;
        double finish = startPaired + pulseWidth;

        if (t > startPaired && t < finish + Modulation.T_TOLERANCE) {
            intensity += ampPaired;
        }
    }

    /** Intensity of the stimulus at the last step computed. */
    public double intensity() {
        return intensity;
    }

    /** How many stimuli have begun: each time the intensity rises, with a pulse of either train. */
    public int stimuli() {
        return stimuli;
    }

    /** Period of the main train (ms) at the last step computed inside [tini, tfin]. */
    public double period() {
        return period;
    }

    /** Frequency of the pulses (Hz), already limited by the step. */
    public double freq() {
        return freq;
    }

    /** Duration of each pulse (ms). */
    public double pulseWidth() {
        return pulseWidth;
    }

    /** The steps of every pulse, or 0 under the rule of the original. */
    public int pulseSteps() {
        return pulseSteps;
    }

    /** Frequency of the paired train (Hz). */
    public double freqPaired() {
        return freqPaired;
    }
}
