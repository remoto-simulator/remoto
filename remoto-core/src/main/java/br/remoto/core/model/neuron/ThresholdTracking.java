package br.remoto.core.model.neuron;

import br.remoto.core.model.neuron.AxonNode.Kind;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * Threshold tracking on the node of Ranvier of {@link AxonNode} (issue #128): the four protocols of
 * the clinical examination of the excitability of nerves, with the measures they report. Before each
 * test the axon goes through a conditioning current or pulse, and the test pulse is adjusted until
 * the response is at its target; what is recorded is that stimulus, not the response.
 *
 * <p><b>Why one axon stands for the nerve.</b> In the nerve the target is a share of the maximal M
 * wave (or sensory potential), and the stimulus that gives it is the threshold of the axon that
 * completes that share. Here every axon of a kind has the same channels, and its threshold only
 * scales the stimulus, so the axon at the target sees the conditioning current as the same share of
 * its own threshold at any target, and the change of threshold, in percent, is that of one node. The
 * test of this class checks it on a pool of axons of different thresholds.
 *
 * <p>The protocols are those of Kiernan, Burke, Andersen and Bostock (2000, <i>Muscle Nerve</i>
 * 23:399-409) with the extensions of Howells, Trevillion, Bostock and Burke (2012, <i>J Physiol</i>
 * 590:1625-1640): the hyperpolarizing currents of −70% for 200 ms and −100% for 300 ms. Every
 * threshold is that of an axon that starts at rest, so a protocol has no memory of the test before.
 * The change of threshold is written as in those papers: a <i>threshold reduction</i> in the
 * electrotonus and in the current–threshold relationship, {@code 100 (1 − I/I₀)}, positive when
 * the axon is easier to excite, and a <i>threshold change</i> in the recovery cycle,
 * {@code 100 (I/I₀ − 1)}, negative when it is.
 */
public final class ThresholdTracking {

    /** The pulses of the strength–duration curve (ms) of Howells et al. (2012). */
    private static final double[] MOTOR_WIDTHS = {0.2, 0.4, 0.6, 0.8, 1.0};
    private static final double[] SENSORY_WIDTHS = {0.1, 0.2, 0.3, 0.4, 0.5};

    /** The conditioning currents of the electrotonus: percent of the control threshold and duration (ms). */
    private static final double[][] ELECTROTONUS = {{40, 100}, {20, 100}, {-20, 100}, {-40, 100}, {-70, 200}, {-100, 300}};
    /** How long the threshold is followed after the end of the current (ms). */
    private static final double AFTER = 100;

    /** The current–threshold relationship: from +50 to −100% in steps of 10%, for 200 ms. */
    private static final double CURRENT_THRESHOLD_DURATION = 200;

    /** The 18 intervals of the recovery cycle (ms), evenly spaced in the logarithm. */
    private static final double[] INTERVALS = {2, 2.5, 3.2, 4, 5, 6.3, 7.9, 10, 13, 18, 24, 32, 42, 56, 75, 100, 140, 200};

    /** The response counts if the node fires up to this long after the test pulse (ms), as in {@link AxonNode}. */
    private static final double LATENCY = 5;
    /** The bisection stops when the bracket is this share of the control threshold. */
    private static final double TOLERANCE = 1e-4;
    /** A stimulus of this many times the control threshold that does not excite the axon: refractory. */
    private static final double REFRACTORY = 64;

    /** One value of a curve: {@code value} is null where no stimulus excites the axon. */
    public record Point(double x, Double value) {
    }

    /** A number that a protocol reports, with its unit and how it is taken from the curves. */
    public record Measure(String name, Double value, String unit, String how) {
    }

    /** The electrotonus of one conditioning current: threshold reduction (%) against the start of the test (ms). */
    public record Electrotonus(double currentPercent, double durationMs, List<Point> points) {
    }

    /**
     * The result of the four protocols.
     *
     * @param kind motor or sensory
     * @param celsius the temperature of the node (°C)
     * @param stepMs the step (ms)
     * @param testWidthMs the test pulse of every protocol but the first (ms)
     * @param supramaximal the conditioning pulse of the recovery cycle, in control thresholds
     * @param strengthDuration threshold against the width of the pulse (ms), in control thresholds
     * @param electrotonus one curve per conditioning current
     * @param currentThreshold threshold reduction (%) against the conditioning current (%)
     * @param recovery threshold change (%) against the interval from start to start (ms)
     * @param measures the numbers the protocols report
     */
    public record Result(Kind kind, double celsius, double stepMs, double testWidthMs, double supramaximal,
                         List<Point> strengthDuration, List<Electrotonus> electrotonus,
                         List<Point> currentThreshold, List<Point> recovery, List<Measure> measures) {

        /** The value of a measure by its name; NaN where it does not exist. */
        public double measure(String name) {
            for (Measure m : measures) {
                if (m.name().equals(name)) {
                    return m.value() == null ? Double.NaN : m.value();
                }
            }
            throw new IllegalArgumentException("no measure named " + name);
        }
    }

    private final Kind kind;
    private final double celsius;
    private final double step;
    private final double testWidth;
    private final double supramaximal;
    private final AxonNode rest;
    private final double control;

    /**
     * @param kind motor or sensory
     * @param celsius the temperature of the node (°C); 36 is that of the parameters of the article
     * @param step the step (ms), the one of the simulation
     * @param testWidth the width of the test pulse (ms); a whole number of steps
     * @param supramaximal the conditioning pulse of the recovery cycle, of 1 ms, in control thresholds;
     *     more than 1
     */
    public ThresholdTracking(Kind kind, double celsius, double step, double testWidth, double supramaximal) {
        if (!(step > 0) || step > 0.1) {
            throw new IllegalArgumentException("the step must be above 0 and up to 0.1 ms: " + step);
        }
        if (!(testWidth >= step) || testWidth > 2) {
            throw new IllegalArgumentException("the test pulse must last from one step to 2 ms: " + testWidth);
        }
        if (!(supramaximal > 1) || supramaximal > 20) {
            throw new IllegalArgumentException("the conditioning pulse of the recovery cycle must be above 1 "
                    + "and up to 20 times the threshold: " + supramaximal);
        }
        this.kind = kind;
        this.celsius = celsius;
        this.step = step;
        this.testWidth = testWidth;
        this.supramaximal = supramaximal;
        this.rest = new AxonNode(kind, step, 1, celsius);
        this.control = threshold(rest, t -> 0, 0, testWidth, 1);
    }

    /** The four protocols, in the order of the examination. */
    public Result run() {
        List<Measure> m = new ArrayList<>();
        List<Point> strengthDuration = strengthDuration(m);
        List<Electrotonus> electrotonus = new ArrayList<>();
        for (double[] c : ELECTROTONUS) {
            electrotonus.add(electrotonus(c[0], c[1]));
        }
        electrotonusMeasures(electrotonus, m);
        List<Point> currentThreshold = currentThreshold(m);
        List<Point> recovery = recovery(m);
        return new Result(kind, celsius, step, testWidth, supramaximal, strengthDuration,
                List.copyOf(electrotonus), currentThreshold, recovery, List.copyOf(m));
    }

    // ------------------------------------------------------------------ the four protocols

    private List<Point> strengthDuration(List<Measure> m) {
        double[] widths = kind == Kind.MOTOR ? MOTOR_WIDTHS : SENSORY_WIDTHS;
        double[] charge = new double[widths.length];
        List<Point> points = new ArrayList<>();
        for (int i = 0; i < widths.length; i++) {
            double relative = threshold(rest, t -> 0, 0, widths[i], control) / control;
            points.add(new Point(widths[i], relative));
            charge[i] = relative * widths[i];
        }
        // Weiss: the threshold charge is a line in the width, Q = Rh (w + SDTC)
        double[] line = line(widths, charge);
        m.add(new Measure("strengthDurationTimeConstant", line[1] / line[0] * 1000, "µs",
                "Weiss's law, the line of the threshold charge against the width of the pulse"));
        m.add(new Measure("rheobase", line[0], "control thresholds", "the slope of the same line"));
        return List.copyOf(points);
    }

    private Electrotonus electrotonus(double percent, double duration) {
        DoubleUnaryOperator current = t -> t < duration - step / 2 ? percent / 100 * control : 0;
        List<Double> delays = new ArrayList<>();
        for (double d = 0; d < duration; d += 10) {
            delays.add(d);
        }
        delays.add(duration - testWidth); // the last test inside the current ends with it
        for (double d = 0; d <= AFTER; d += 10) {
            delays.add(duration + d);
        }
        return new Electrotonus(percent, duration, reductions(current, delays));
    }

    private List<Point> currentThreshold(List<Measure> m) {
        List<Point> points = new ArrayList<>();
        Map<Integer, Double> reduction = new LinkedHashMap<>();
        for (int percent = 50; percent >= -100; percent -= 10) {
            double level = percent / 100.0 * control;
            Point p = reductions(t -> level, List.of(CURRENT_THRESHOLD_DURATION)).getFirst();
            points.add(new Point(percent, p.value()));
            reduction.put(percent, p.value() == null ? Double.NaN : p.value());
        }
        m.add(new Measure("restingIvSlope", slope(reduction, -10, 10), "1",
                "slope of the current against the threshold reduction, from −10 to +10% of the control threshold"));
        double minimum = Double.POSITIVE_INFINITY;
        for (int c = -90; c <= 40; c += 10) {
            minimum = Math.min(minimum, slope(reduction, c - 10, c + 10));
        }
        m.add(new Measure("minimumIvSlope", minimum, "1", "the smallest slope over three consecutive currents"));
        m.add(new Measure("hyperpolarizingIvSlope", slope(reduction, -100, -80), "1",
                "the same slope from −100 to −80%"));
        return List.copyOf(points);
    }

    private List<Point> recovery(List<Measure> m) {
        // the conditioning pulse of 1 ms starts at 0; the interval goes from start to start
        DoubleUnaryOperator pulse = t -> t < 1 - step / 2 ? supramaximal * control : 0;
        List<Double> intervals = new ArrayList<>();
        for (double i : INTERVALS) {
            intervals.add(i);
        }
        List<Point> points = new ArrayList<>();
        for (Point p : reductions(pulse, intervals)) {
            points.add(new Point(p.x(), p.value() == null ? null : -p.value()));
        }
        int n = points.size();
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = points.get(i).x();
            y[i] = points.get(i).value() == null ? Double.POSITIVE_INFINITY : points.get(i).value();
        }
        Double refractory = null;
        for (int i = 0; i + 1 < n; i++) {
            if (y[i] > 0 && y[i + 1] <= 0 && Double.isFinite(y[i])) {
                double share = y[i] / (y[i] - y[i + 1]);
                refractory = StrictMath.exp(StrictMath.log(x[i]) + share * (StrictMath.log(x[i + 1]) - StrictMath.log(x[i])));
                break;
            }
        }
        m.add(new Measure("relativeRefractoryPeriod", refractory, "ms",
                "the first interval at which the threshold crosses the control, on a logarithmic axis"));
        m.add(new Measure("refractoriness", points.get(1).value(), "%", "threshold change at 2.5 ms"));
        int low = 1;
        for (int i = 1; i < n - 1; i++) {
            if (y[i] < y[low]) {
                low = i;
            }
        }
        m.add(new Measure("superexcitability", finite(mean3(y, low)), "%",
                "the mean of the three intervals around the smallest threshold"));
        int high = -1;
        for (int i = 1; i < n - 1; i++) {
            if (x[i] > 10 && (high < 0 || y[i] > y[high])) {
                high = i;
            }
        }
        m.add(new Measure("subexcitability", finite(mean3(y, high)), "%",
                "the mean of the three intervals around the largest threshold after 10 ms"));
        return List.copyOf(points);
    }

    private static void electrotonusMeasures(List<Electrotonus> curves, List<Measure> m) {
        for (double percent : new double[] {40, -40}) {
            String name = percent > 0 ? "TEd" : "TEh";
            Electrotonus e = curve(curves, percent);
            for (int[] window : new int[][] {{10, 30}, {40, 60}, {90, 100}}) {
                double sum = 0;
                int n = 0;
                for (Point p : e.points()) {
                    if (p.x() >= window[0] && p.x() <= window[1] && p.x() < e.durationMs()) {
                        sum += value(p);
                        n++;
                    }
                }
                m.add(new Measure(name + window[0] + "-" + window[1], finite(sum / n), "%",
                        "mean threshold reduction of the tests from " + window[0] + " to " + window[1]
                                + " ms of " + percentText(percent) + " for 100 ms"));
            }
            double after = percent > 0 ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
            for (Point p : e.points()) {
                if (p.x() >= e.durationMs()) {
                    after = percent > 0 ? Math.min(after, value(p)) : Math.max(after, value(p));
                }
            }
            m.add(new Measure(percent > 0 ? "TEdUndershoot" : "TEhOvershoot", finite(after), "%",
                    (percent > 0 ? "the smallest" : "the largest") + " threshold reduction after the end of "
                            + percentText(percent)));
        }
        for (double percent : new double[] {-70, -100}) {
            Electrotonus e = curve(curves, percent);
            Point peak = null;
            Point last = null;
            for (Point p : e.points()) {
                if (p.x() < e.durationMs()) {
                    if (peak == null || value(p) < value(peak)) {
                        peak = p;
                    }
                    last = p;
                }
            }
            String name = "TEh" + (percent == -70 ? "70" : "100");
            String of = percentText(percent) + " for " + (int) e.durationMs() + " ms";
            m.add(new Measure(name + "Peak", peak.value(), "%", "the smallest threshold reduction during " + of));
            m.add(new Measure(name + "PeakTime", peak.x(), "ms", "the start of the test at that peak"));
            m.add(new Measure(name + "End", last.value(), "%", "threshold reduction at the end of " + of));
        }
    }

    // ------------------------------------------------------------------ the tracking

    /**
     * The threshold reduction (%) of a test pulse at each delay (ms, from the start of the conditioning
     * current), which may be given in any order of growing time.
     */
    private List<Point> reductions(DoubleUnaryOperator conditioning, List<Double> delays) {
        List<Point> points = new ArrayList<>();
        AxonNode node = rest.copy();
        int now = 0;
        for (double delay : delays) {
            int at = (int) Math.round(delay / step);
            for (; now < at; now++) {
                node.step(conditioning.applyAsDouble(now * step));
            }
            double threshold = threshold(node, conditioning, at, testWidth, control);
            points.add(new Point(delay, finite(100 * (1 - threshold / control))));
        }
        return List.copyOf(points);
    }

    /**
     * The smallest test pulse that excites an axon in a given state, added to the conditioning current:
     * the target of the tracking. NaN if none up to {@value #REFRACTORY} times the guess does.
     *
     * @param start the step at which the test pulse starts
     */
    private double threshold(AxonNode state, DoubleUnaryOperator conditioning, int start, double width, double guess) {
        double low = 0;
        double high = 2 * guess;
        while (!fires(state, conditioning, start, width, high)) {
            low = high;
            high *= 2;
            if (high > REFRACTORY * guess) {
                return Double.NaN;
            }
        }
        while (high - low > TOLERANCE * guess) {
            double middle = (low + high) / 2;
            if (fires(state, conditioning, start, width, middle)) {
                high = middle;
            } else {
                low = middle;
            }
        }
        return (low + high) / 2;
    }

    private boolean fires(AxonNode state, DoubleUnaryOperator conditioning, int start, double width, double test) {
        AxonNode node = state.copy();
        int pulse = (int) Math.round(width / step);
        int total = pulse + (int) Math.round(LATENCY / step);
        for (int i = 0; i < total; i++) {
            if (node.step(conditioning.applyAsDouble((start + i) * step) + (i < pulse ? test : 0))) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ arithmetic

    /** The slope of the current against the threshold reduction between two currents, by least squares. */
    private static double slope(Map<Integer, Double> reduction, int from, int to) {
        int n = (to - from) / 10 + 1;
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            y[i] = from + 10 * i;
            x[i] = reduction.get(from + 10 * i);
        }
        return line(x, y)[0];
    }

    /** Least squares: slope and intercept. */
    private static double[] line(double[] x, double[] y) {
        double mx = 0;
        double my = 0;
        for (int i = 0; i < x.length; i++) {
            mx += x[i] / x.length;
            my += y[i] / x.length;
        }
        double xy = 0;
        double xx = 0;
        for (int i = 0; i < x.length; i++) {
            xy += (x[i] - mx) * (y[i] - my);
            xx += (x[i] - mx) * (x[i] - mx);
        }
        double slope = xy / xx;
        return new double[] {slope, my - slope * mx};
    }

    private static double mean3(double[] y, int i) {
        return (y[i - 1] + y[i] + y[i + 1]) / 3;
    }

    private static double value(Point p) {
        return p.value() == null ? Double.NaN : p.value();
    }

    private static Double finite(double v) {
        return Double.isFinite(v) ? v : null;
    }

    private static String percentText(double percent) {
        return (percent > 0 ? "+" : "−") + (int) Math.abs(percent) + "%";
    }

    private static Electrotonus curve(List<Electrotonus> curves, double percent) {
        return curves.stream().filter(e -> e.currentPercent() == percent).findFirst().orElseThrow();
    }
}
