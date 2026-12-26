package br.remoto.core.model.signal;

import br.remoto.core.text.Texts;
import br.remoto.core.model.random.Draws;
import br.remoto.core.model.random.Rng;

/**
 * A signal that modulates a descending command, an injected current, the stimulation of a nerve or a
 * biomechanical input. It is 0 outside the window {@code [tini, tfin + T_TOLERANCE]} (ms).
 *
 * <p>The expressions are those of the original ReMoto, with the particularities of some shapes:
 * <ul>
 *   <li>the sine loses 7 after 120 s;</li>
 *   <li>the "custom" shape is the square one with a fixed amplitude, 12.35 in the first 10 s after
 *   {@code tini} and 13.75 after that, whatever {@code amp} is. The original wrote that amplitude back
 *   into the signal; here the signal does not change, and the value computed is the same;</li>
 *   <li>the random and the gamma shapes draw at each evaluation, from {@link Rng}. An injected current, which a
 *   step evaluates several times, takes one draw for the whole step instead ({@link #draw} and {@link #held}).</li>
 * </ul>
 *
 * <p>The "series" shape, which the original did not have (the ReMoto in Fortran accepts any series of
 * rates), is a series of points (time in ms, value) with linear interpolation; two points at the same
 * time make a step. The window goes from the first to the last point.
 *
 * @param freq frequency (Hz) of the sine, of the AM and of the square
 * @param width width (ms) of the pulse of the square and of the ramps; in the gamma, the order
 * @param delay delay (ms) of the sine and of the AM
 * @param modFreq frequency (Hz) of the modulating wave of the AM
 * @param modFactor depth of the modulation of the AM
 * @param series the points of the "series" shape, time and value in turn ({@code t0, v0, t1, v1...});
 *     null in the other shapes
 */
public record Modulation(Shape shape, double tini, double tfin, double amp, double freq,
        double width, double delay, double modFreq, double modFactor, double[] series) {

    /** Slack in the comparisons of time (ms), the same as in the original. */
    public static final double T_TOLERANCE = 0.001;

    /** The shapes of the signal, by the codes of the configuration. */
    public enum Shape {
        NONE("none"),
        CONSTANT("constant"),
        SINE("sine"),
        SQUARE("square"),
        RAMP("ramp"),
        CUSTOM("custom"),
        RANDOM("random"),
        TRIANGLE("triangle"),
        TRAPEZOID("trapezoid"),
        STOCHASTIC_GAMMA("stochastic"),
        AM("AM"),
        /** Series of points (time, value), interpolated; it did not exist in the original. */
        SERIES("series"),
        /**
         * A signal without a code (null in the database). As in the original, it is 0 outside the window and
         * fails when it is evaluated inside it.
         */
        UNDEFINED(null);

        private final String code;

        Shape(String code) {
            this.code = code;
        }

        /** The code of this shape in the configuration; null for {@link #UNDEFINED}. */
        public String code() {
            return code;
        }

        /** The shape of a code of the configuration; an unknown code does not modulate (it is 0). */
        public static Shape of(String code) {
            if (code == null) {
                return UNDEFINED;
            }
            for (Shape shape : values()) {
                if (code.equals(shape.code)) {
                    return shape;
                }
            }
            return NONE;
        }
    }

    public Modulation {
        if (shape == null) {
            throw new IllegalArgumentException("the shape of the signal is null: use Shape.UNDEFINED");
        }
        if (shape == Shape.SERIES) {
            checkSeries(series);
        }
    }

    /** The shapes of the original, without a series. */
    public Modulation(Shape shape, double tini, double tfin, double amp, double freq,
            double width, double delay, double modFreq, double modFactor) {
        this(shape, tini, tfin, amp, freq, width, delay, modFreq, modFactor, null);
    }

    /** A series of points ({@code t0, v0, t1, v1...}), with the window from the first to the last. */
    public static Modulation series(double[] points) {
        checkSeries(points);
        return new Modulation(Shape.SERIES, points[0], points[points.length - 2], 0, 0, 0, 0, 0, 0,
                points.clone());
    }

    /**
     * Checks a series: at least two points, finite numbers and times that do not go back.
     *
     * @throws IllegalArgumentException if it is not valid
     */
    public static void checkSeries(double[] points) {
        if (points == null || points.length < 4 || points.length % 2 != 0) {
            throw new IllegalArgumentException(Texts.text("series.tooShort", "the series needs at least two "
                    + "points (time and value)"));
        }
        for (int i = 0; i < points.length; i++) {
            if (!Double.isFinite(points[i])) {
                throw new IllegalArgumentException(Texts.text("series.notNumber", "the series has a value that "
                        + "is not a number: {0}", String.valueOf(points[i])));
            }
            if (i % 2 == 0 && i >= 2 && points[i] < points[i - 2]) {
                throw new IllegalArgumentException(Texts.text("series.timesBack", "the times of the series "
                        + "cannot go back: {0} and then {1}", String.valueOf(points[i - 2]), String.valueOf(points[i])));
            }
        }
    }

    /**
     * Reads a series written as points separated by ";" or a line break, each with the time (ms) and the
     * value separated by a space or ":" ("0 20; 1000 40"), with the point as the decimal mark.
     */
    public static double[] parseSeries(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String[] pairs = text.trim().split("\\s*[;\\n]\\s*");
        double[] points = new double[pairs.length * 2];
        int n = 0;
        for (String pair : pairs) {
            if (pair.isBlank()) {
                continue;
            }
            String[] f = pair.trim().split("\\s*:\\s*|\\s+");
            if (f.length != 2) {
                throw new IllegalArgumentException(Texts.text("series.pointFormat", "each point of the series is "
                        + "a time (ms) and a value: \"{0}\"", pair));
            }
            try {
                points[n++] = Double.parseDouble(f[0]);
                points[n++] = Double.parseDouble(f[1]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(Texts.text("series.badNumber", "invalid number in the series "
                        + "(use a decimal point): \"{0}\"", pair));
            }
        }
        double[] result = java.util.Arrays.copyOf(points, n);
        checkSeries(result);
        return result;
    }

    /** A série no formato de {@link #parseSeries}. */
    public static String formatSeries(double[] points) {
        if (points == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < points.length; i += 2) {
            sb.append(i == 0 ? "" : "; ").append(number(points[i])).append(' ').append(number(points[i + 1]));
        }
        return sb.toString();
    }

    private static String number(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
    }

    /** The value of the signal at {@code time} (ms). */
    public double value(double time) {
        if (time < tini || time > tfin + T_TOLERANCE) {
            return 0;
        }
        return switch (shape) {
            case NONE -> 0;
            case CONSTANT -> amp;
            case SINE -> sine(time);
            case SQUARE -> square(time, amp);
            case RAMP -> ramp(time);
            case CUSTOM -> square(time, time < 10000 + tini ? 12.35 : 13.75);
            case RANDOM, STOCHASTIC_GAMMA -> draw();
            case TRIANGLE -> triangle(time);
            case TRAPEZOID -> trapezoid(time);
            case AM -> am(time);
            case SERIES -> interpolate(time);
            case UNDEFINED -> throw new IllegalStateException("a modulating signal without a code");
        };
    }

    /** Whether the shape is drawn, so that two evaluations at the same time differ: the random and the gamma ones. */
    public boolean isDrawn() {
        return shape == Shape.RANDOM || shape == Shape.STOCHASTIC_GAMMA;
    }

    /**
     * One draw for a step that goes from {@code from} to {@code to} (ms), for {@link #held}. It draws if the window of
     * the signal reaches the step, which the times alone decide; otherwise it draws nothing and gives 0.
     */
    public double draw(double from, double to) {
        return to < tini || from > tfin + T_TOLERANCE ? 0 : draw();
    }

    /** The value at {@code time} (ms) of a drawn shape whose draw for the step is {@code drawn}: that one in the window, 0 out of it. */
    public double held(double time, double drawn) {
        return time < tini || time > tfin + T_TOLERANCE ? 0 : drawn;
    }

    private double draw() {
        return shape == Shape.RANDOM ? amp * Rng.random() : Draws.gamma(amp, width);
    }

    private double interpolate(double time) {
        int n = series.length / 2;
        // the last point with a time up to time
        int lo = 0;
        int hi = n - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (series[2 * mid] <= time) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        if (lo == n - 1) {
            return series[2 * lo + 1];
        }
        double t0 = series[2 * lo];
        double t1 = series[2 * lo + 2];
        double v0 = series[2 * lo + 1];
        double v1 = series[2 * lo + 3];
        return t1 == t0 ? v1 : v0 + (v1 - v0) * (time - t0) / (t1 - t0);
    }

    private double sine(double time) {
        double ret = amp * StrictMath.sin(2 * Math.PI * freq * time / 1000 + (2 * Math.PI * freq * -delay / 1000));
        if (time > 120000) {
            ret = ret - 7;
        }
        return ret;
    }

    private double am(double time) {
        return amp * StrictMath.sin(2 * Math.PI * freq * time / 1000 + (2 * Math.PI * freq * -delay / 1000))
                * (1 + modFactor * StrictMath.sin(2 * Math.PI * modFreq * time / 1000));
    }

    private double square(double time, double amplitude) {
        double period = 1000.0 / freq;
        int cycle = (int) ((time - tini) / period);
        double start = tini + cycle * period;
        if (time > start && time < start + width + T_TOLERANCE) {
            return amplitude;
        }
        return 0;
    }

    private double ramp(double time) {
        if (time - tini > width) {
            return amp;
        }
        return amp * (time - tini) / width;
    }

    private double triangle(double time) {
        if (time - tini < width) {
            return amp * (time - tini) / width;
        }
        return -amp * ((time - tini) / width) + 2 * amp;
    }

    private double trapezoid(double time) {
        if (time - tini <= width) {
            return amp * (time - tini) / width;
        } else if (time - tini > width && time - tini <= 2 * width) {
            return amp;
        }
        return -amp * ((time - tini) / (width)) + 3 * amp;
    }
}
