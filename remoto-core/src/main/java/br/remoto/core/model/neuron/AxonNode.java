package br.remoto.core.model.neuron;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The myelinated axon at the point of the stimulus of the nerve: a node of Ranvier and the
 * neighbouring internode, connected by the Barrett-Barrett pathway (under and through the myelin), in
 * the model of the human axon of Bostock, with the parameters of Howells, Trevillion, Bostock and
 * Burke (2012, J Physiol 590:1625-1640), tables 1 and 2 and appendix, for motor and sensory axons.
 *
 * <p>At the node: transient ({@code m³h}) and persistent ({@code mp³}, 1.07% of the permeability)
 * sodium, by the Goldman-Hodgkin-Katz equation with a selectivity of 0.9 for Na⁺; fast ({@code n⁴})
 * and slow ({@code s}) potassium; leak. At the internode: fast and slow potassium, the h current
 * (HCN, {@code q}, selectivity of 0.097 for Na⁺) and leak. The Na⁺/K⁺ pumps are constant currents. The
 * capacitances are those of the node, of the myelin and of the internodal axolemma; the
 * concentrations and the rate constants, those of the paper, at 36 °C.
 *
 * <p>Two choices of this implementation, because the appendix published in PubMed Central has the
 * equations cut on the left:
 * <ul>
 *   <li>the equations of the two voltages are those of the circuit of figure 1 (the myelin between the
 *   periaxonal space and the outside), without neglecting any term; the paper divides that of the
 *   internode by {@code C_ax} alone, which gives the same result, because the capacitance of the
 *   myelin is 200 times smaller;</li>
 *   <li>the currents of the pumps are those that hold the resting potentials of table 1 (−84.4 mV at
 *   the node and −84.6 mV at the internode of the motor axon). Computed so, they give −41 and −9.2 pA
 *   in the motor axon, against −33 and −7.9 pA of the table. At 34 °C, the temperature of the
 *   recordings of the paper, they give −35.4 and −7.5: most of the difference is the temperature
 *   (issue #128, section 29 of MODEL-NOTES.md).</li>
 * </ul>
 *
 * <p>The stimulus enters as a current at the node. The scale is that of the threshold of the
 * configuration (the current, in mA, of a pulse of 1 ms): the current injected is
 * {@code stimulus / threshold} times the current that makes the model fire with a pulse of 1 ms. So
 * the thresholds of each axon still hold, and the model gives the rest: the strength-duration curve
 * (time constant of about 0.4 ms in the motor axon and 0.5 ms in the sensory one), the
 * refractoriness, the supernormality and the accommodation.
 *
 * <p>Temperature (issue #124): {@link #AxonNode(Kind, double, double, double)} puts the node at another
 * temperature by the Q10 of {@link Temperature}: the rates of each gate and every maximal
 * conductance are multiplied by {@code Q10^((T − 36)/10)}, and RT/F, in the Goldman-Hodgkin-Katz
 * current and in the reversal potentials, follows the temperature; the capacitances do not change.
 * Two choices of this implementation: the persistent Na⁺ channels take the Q10 of the activation of
 * the transient ones, and the pumps are still the currents that hold the resting potentials of
 * table 1, so the node rests where it rested at 36 °C (Howells et al. 2013 also needed a
 * hyperpolarization and a shift of I_h to fit their recordings in hyperthermia; neither is here).
 * The threshold of the configuration is that of 36 °C: the scale of the stimulus is calibrated at
 * 36 °C, so at another temperature the same stimulus finds another threshold.
 *
 * <p>The integration uses exponential Euler for the gates and linearized implicit Euler for the
 * voltages, with substeps of up to {@value #FINE_STEP} ms while the node is active (stimulus,
 * depolarization, spike) and one step per step of the simulation when it only recovers. Still at rest,
 * the model computes nothing.
 */
public final class AxonNode {

    /** The two sets of parameters of the paper. */
    public enum Kind {
        MOTOR, SENSORY
    }

    /** Largest substep (ms) while the node is active: the threshold stays within 1% of the converged one. */
    static final double FINE_STEP = 0.005;

    /** The node fires when the voltage passes this value (mV) going up; it rearms below {@link #REARM}. */
    static final double SPIKE = 0;
    private static final double REARM = -60;

    /** Above this voltage (mV), the node is integrated with fine substeps. */
    private static final double ACTIVE = -75;

    private static final double FARADAY = 96485.33;
    private static final double GAS = 8.314462;
    private static final double TEMPERATURE = 273.15 + 36;
    private static final double RT_F = GAS * TEMPERATURE / FARADAY * 1000; // mV

    private static final double NA_I = 9;
    private static final double NA_O = 144.2;
    private static final double K_I = 155;
    private static final double K_O = 4.5;

    private static final double C_NODE = 1.4; // pF
    private static final double C_MYELIN = 1.55;
    private static final double C_AXOLEMMA = 327;

    private static final double SEL_NA = 0.9;
    private static final double SEL_H = 0.097;
    private static final double E_K = reversal(RT_F, 0);
    private static final double E_H = reversal(RT_F, SEL_H);

    // Kf e Ks: iguais no motor e no sensitivo (tabela 2)
    private static final double[] ALPHA_N = {0.0221, -90.8, 7.7};
    private static final double[] BETA_N = {0.0393, -73.6, 7.35};
    private static final double[] ALPHA_S = {0.00563, -23.5, 12.7};
    private static final double[] BETA_S = {0.00341, -91.1, 11.7};

    private static final Map<String, Double> THRESHOLDS = new ConcurrentHashMap<>();

    /** The parameters of a type of axon (tables 1 and 2; nS, mV, ms⁻¹). */
    private record Params(double pNa, double napFraction, double gKsNode, double gKsInternode, double gKfNode,
            double gKfInternode, double gH, double gLeakNode, double gLeakInternode, double gBB, double restNode,
            double restInternode, double[] alphaM, double[] betaM, double[] alphaMp, double[] betaMp,
            double[] alphaH, double[] betaH, double[] q, double[] alphaN, double[] betaN, double[] alphaS,
            double[] betaS) {

        /** These parameters at {@code celsius}: the rates and the conductances by their Q10 (issue #124). */
        Params at(double celsius) {
            double na = Temperature.factor(Temperature.Q10_NA_ACTIVATION, celsius);
            double inact = Temperature.factor(Temperature.Q10_NA_INACTIVATION, celsius);
            double k = Temperature.factor(Temperature.Q10_K_AND_HCN, celsius);
            double g = Temperature.factor(Temperature.Q10_CONDUCTANCE, celsius);
            return new Params(pNa * g, napFraction, gKsNode * g, gKsInternode * g, gKfNode * g, gKfInternode * g,
                    gH * g, gLeakNode * g, gLeakInternode * g, gBB * g, restNode, restInternode,
                    rate(alphaM, na), rate(betaM, na), rate(alphaMp, na), rate(betaMp, na),
                    rate(alphaH, inact), rate(betaH, inact), rate(q, k),
                    rate(alphaN, k), rate(betaN, k), rate(alphaS, k), rate(betaS, k));
        }

        /** The constants of a rate with its scale (the first one) multiplied by {@code factor}. */
        private static double[] rate(double[] c, double factor) {
            double[] scaled = c.clone();
            scaled[0] *= factor;
            return scaled;
        }
    }

    private static final Params MOTOR = new Params(4.35e-9, 0.0107, 56.7, 0.57, 18.2, 207, 2.95, 1.97, 4, 35.9,
            -84.4, -84.6,
            new double[] {6.54, -18.5, 10.3}, new double[] {0.302, -22.8, 9.16},
            new double[] {3.27, -36.5, 10.3}, new double[] {0.151, -40.8, 9.16},
            new double[] {0.126, -115.1, 15.6}, new double[] {8.60, -32.9, 19.0},
            new double[] {0.00522, -107.3, -12.2}, ALPHA_N, BETA_N, ALPHA_S, BETA_S);

    private static final Params SENSORY = new Params(4.35e-9, 0.0107, 29.1, 1.74, 19.4, 205, 4.1, 1.69, 3.65, 40.3,
            -80.3, -81.3,
            new double[] {6.25, -18.3, 10.3}, new double[] {0.289, -22.6, 9.16},
            new double[] {3.13, -36.3, 10.3}, new double[] {0.145, -40.6, 9.16},
            new double[] {0.153, -113.8, 11.9}, new double[] {10.5, -31.6, 14.5},
            new double[] {0.00522, -94.2, -12.2}, ALPHA_N, BETA_N, ALPHA_S, BETA_S);

    private final Kind kind;
    private final Params p;
    /** The temperature of the node (°C), and what follows it: RT/F (mV) and the reversal potentials. */
    private final double celsius;
    private final double rtF;
    private final double eK;
    private final double eH;
    private final double step;
    private final int substeps;
    /** pA injetados por mA de estímulo. */
    private final double gain;

    private final double pumpNode;
    private final double pumpInternode;
    private final double[] restGates = new double[8];

    // voltages (mV) and gates: m, mp, h, n, s at the node; n*, s*, q at the internode
    private double e;
    private double eInternode;
    private final double[] gates = new double[8];

    private boolean atRest = true;
    private boolean armed = true;

    /**
     * @param step the step of the simulation (ms)
     * @param threshold1ms the threshold of the axon in the configuration: the intensity (mA) of a pulse of
     *     1 ms that makes it fire; greater than zero
     */
    public AxonNode(Kind kind, double step, double threshold1ms) {
        this(kind, step, threshold1ms, Temperature.REFERENCE_NODE);
    }

    /**
     * The node at another temperature (issue #124). At 36 °C it is exactly the node of
     * {@link #AxonNode(Kind, double, double)}.
     *
     * @param celsius the temperature of the axon at the stimulus site (°C), from
     *     {@link Temperature#MIN} to {@link Temperature#MAX}
     */
    public AxonNode(Kind kind, double step, double threshold1ms, double celsius) {
        this(kind, step, gain(kind, step, threshold1ms), params(kind, Temperature.check("the temperature of the node", celsius)),
                celsius);
    }

    /** @param gain pA injetados por unidade de estímulo */
    private AxonNode(Kind kind, double step, double gain, Params params, double celsius) {
        this.kind = kind;
        this.p = params;
        this.celsius = celsius;
        if (celsius == Temperature.REFERENCE_NODE) {
            rtF = RT_F;
            eK = E_K;
            eH = E_H;
        } else {
            rtF = GAS * (273.15 + celsius) / FARADAY * 1000;
            eK = reversal(rtF, 0);
            eH = reversal(rtF, SEL_H);
        }
        this.step = step;
        this.substeps = Math.max(1, (int) Math.ceil(step / FINE_STEP - 1e-9));
        this.gain = gain;

        e = p.restNode();
        eInternode = p.restInternode();
        steadyGates(e, eInternode, restGates);
        System.arraycopy(restGates, 0, gates, 0, 8);
        double bb = p.gBB() * (e - eInternode);
        pumpNode = -(nodeChannels(e) + bb);
        pumpInternode = -(internodeChannels(eInternode) - bb);
    }

    /** This node in the state it is in, to go on apart from it (threshold tracking, issue #128). */
    AxonNode copy() {
        AxonNode node = new AxonNode(kind, step, gain, p, celsius);
        node.e = e;
        node.eInternode = eInternode;
        System.arraycopy(gates, 0, node.gates, 0, gates.length);
        node.atRest = atRest;
        node.armed = armed;
        return node;
    }

    /**
     * Advances one step with the intensity of the stimulus at this step (mA).
     *
     * @return whether the node fired at this step
     */
    public boolean step(double stimulus) {
        if (stimulus == 0 && atRest) {
            return false;
        }
        atRest = false;
        double injected = stimulus * gain;
        boolean fine = stimulus != 0 || e > ACTIVE || !armed;
        boolean fired = false;
        int n = fine ? substeps : 1;
        double h = step / n;
        for (int i = 0; i < n; i++) {
            advance(h, injected);
            if (armed && e > SPIKE) {
                fired = true;
                armed = false;
            } else if (!armed && e < REARM) {
                armed = true;
            }
        }
        if (stimulus == 0 && armed && nearRest()) {
            e = p.restNode();
            eInternode = p.restInternode();
            System.arraycopy(restGates, 0, gates, 0, 8);
            atRest = true;
        }
        return fired;
    }

    /** Voltage of the node (mV). */
    public double potential() {
        return e;
    }

    /** Voltage of the internodal axolemma (mV). */
    public double internodePotential() {
        return eInternode;
    }

    /** Currents of the pumps (pA) at the node and at the internode, those that hold the rest. */
    public double[] pumps() {
        return new double[] {pumpNode, pumpInternode};
    }

    public Kind kind() {
        return kind;
    }

    /** The temperature of the node (°C). */
    public double temperature() {
        return celsius;
    }

    /** The parameters of a kind of axon at a temperature: those of the article at 36 °C. */
    private static Params params(Kind kind, double celsius) {
        Params reference = kind == Kind.MOTOR ? MOTOR : SENSORY;
        return celsius == Temperature.REFERENCE_NODE ? reference : reference.at(celsius);
    }

    /**
     * The current (pA) of a pulse of 1 ms that makes the model fire from rest, at the given step: the
     * reference of the scale of the stimulus. Computed once for each type and step.
     */
    public static double thresholdCurrent(Kind kind, double step) {
        return THRESHOLDS.computeIfAbsent(kind + "@" + step, k -> calibrate(kind, step));
    }

    private static double calibrate(Kind kind, double step) {
        int pulse = (int) Math.round(1.0 / step);
        double lo = 0;
        double hi = 100_000;
        for (int i = 0; i < 50 && hi - lo > hi * 1e-9; i++) {
            double mid = (lo + hi) / 2;
            if (fires(kind, step, mid, pulse)) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        return hi;
    }

    /** Whether a pulse of {@code steps} steps with {@code current} pA makes the node fire within 5 ms. */
    static boolean fires(Kind kind, double step, double current, int steps) {
        AxonNode node = new AxonNode(kind, step, 1.0, kind == Kind.MOTOR ? MOTOR : SENSORY, Temperature.REFERENCE_NODE);
        int total = steps + (int) Math.round(5 / step);
        for (int i = 0; i < total; i++) {
            if (node.step(i < steps ? current : 0)) {
                return true;
            }
        }
        return false;
    }

    private static double gain(Kind kind, double step, double threshold1ms) {
        if (!(threshold1ms > 0)) {
            throw new IllegalArgumentException("the threshold of the axon has to be greater than zero: " + threshold1ms);
        }
        return thresholdCurrent(kind, step) / threshold1ms;
    }

    private boolean nearRest() {
        if (Math.abs(e - p.restNode()) > 1e-4 || Math.abs(eInternode - p.restInternode()) > 1e-4) {
            return false;
        }
        for (int i = 0; i < 8; i++) {
            if (Math.abs(gates[i] - restGates[i]) > 1e-6) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ integration

    private void advance(double h, double injected) {
        // gates: exponential Euler, with the voltages of the start of the substep
        relax(0, alphaM(e), betaM(e), h);
        relax(1, f1(p.alphaMp(), e), f2(p.betaMp(), e), h);
        relax(2, f2(p.alphaH(), e), betaH(e), h);
        relax(3, f1(p.alphaN(), e), f2(p.betaN(), e), h);
        relax(4, f1(p.alphaS(), e), f2(p.betaS(), e), h);
        relax(5, f1(p.alphaN(), eInternode), f2(p.betaN(), eInternode), h);
        relax(6, f1(p.alphaS(), eInternode), f2(p.betaS(), eInternode), h);
        double x = StrictMath.exp((eInternode - p.q()[1]) / p.q()[2]);
        relax(7, p.q()[0] * x, p.q()[0] / x, h);

        // voltages: implicit Euler with the currents linearized around the present voltages.
        // (C_n + C_my) dE/dt − C_my dE*/dt = I_inj − I_node − I_BB
        // (C_ax + C_my) dE*/dt − C_my dE/dt = I_BB − I_internode
        double iNode = nodeChannels(e) + pumpNode;
        double gNode = (nodeChannels(e + 1e-3) + pumpNode - iNode) / 1e-3;
        double iInternode = internodeChannels(eInternode) + pumpInternode;
        double gInternode = (internodeChannels(eInternode + 1e-3) + pumpInternode - iInternode) / 1e-3;
        double gBB = p.gBB();
        double bb = gBB * (e - eInternode);

        double a11 = (C_NODE + C_MYELIN) / h + gNode + gBB;
        double a12 = -C_MYELIN / h - gBB;
        double a22 = (C_AXOLEMMA + C_MYELIN) / h + gInternode + gBB;
        double b1 = injected - iNode - bb;
        double b2 = bb - iInternode;
        double det = a11 * a22 - a12 * a12;
        e += (b1 * a22 - a12 * b2) / det;
        eInternode += (a11 * b2 - a12 * b1) / det;
    }

    private void relax(int i, double alpha, double beta, double h) {
        double sum = alpha + beta;
        double inf = alpha / sum;
        gates[i] = inf + (gates[i] - inf) * StrictMath.exp(-h * sum);
    }

    /** Ionic currents of the node (pA), without the pump. */
    private double nodeChannels(double v) {
        double m = gates[0];
        double mp = gates[1];
        double hh = gates[2];
        double n = gates[3];
        double s = gates[4];
        double n2 = n * n;
        return (m * m * m * hh + p.napFraction() * mp * mp * mp) * ghk(v)
                + p.gKfNode() * n2 * n2 * (v - eK)
                + p.gKsNode() * s * (v - eK)
                + p.gLeakNode() * (v - p.restNode());
    }

    /** Ionic currents of the internode (pA), without the pump. */
    private double internodeChannels(double v) {
        double n = gates[5];
        double s = gates[6];
        double q = gates[7];
        double n2 = n * n;
        return p.gKfInternode() * n2 * n2 * (v - eK)
                + p.gKsInternode() * s * (v - eK)
                + p.gH() * q * (v - eH)
                + p.gLeakInternode() * (v - p.restInternode());
    }

    /** Corrente de Goldman-Hodgkin-Katz pelos canais de Na⁺ totalmente abertos (pA). */
    private double ghk(double v) {
        double u = v / rtF;
        if (Math.abs(u) < 1e-9) {
            u = 1e-9;
        }
        double eu = StrictMath.exp(u);
        double conc = SEL_NA * (NA_O - NA_I * eu) + (1 - SEL_NA) * (K_O - K_I * eu);
        // P (cm³/s) × F u × concentration (mM = 10⁻⁶ mol/cm³) gives A; × 10¹² gives pA
        return p.pNa() * FARADAY * u * conc / (1 - eu) * 1e6;
    }

    private double alphaM(double v) {
        return f1(p.alphaM(), v);
    }

    private double betaM(double v) {
        return f2(p.betaM(), v);
    }

    private double betaH(double v) {
        double[] c = p.betaH();
        return c[0] / (1 + StrictMath.exp((c[1] - v) / c[2]));
    }

    private void steadyGates(double v, double vInternode, double[] out) {
        out[0] = steady(alphaM(v), betaM(v));
        out[1] = steady(f1(p.alphaMp(), v), f2(p.betaMp(), v));
        out[2] = steady(f2(p.alphaH(), v), betaH(v));
        out[3] = steady(f1(p.alphaN(), v), f2(p.betaN(), v));
        out[4] = steady(f1(p.alphaS(), v), f2(p.betaS(), v));
        out[5] = steady(f1(p.alphaN(), vInternode), f2(p.betaN(), vInternode));
        out[6] = steady(f1(p.alphaS(), vInternode), f2(p.betaS(), vInternode));
        double x = StrictMath.exp((vInternode - p.q()[1]) / p.q()[2]);
        out[7] = steady(p.q()[0] * x, p.q()[0] / x);
    }

    private static double steady(double alpha, double beta) {
        return alpha / (alpha + beta);
    }

    /** {@code A (E − B) / (1 − e^((B − E)/C))}. */
    private static double f1(double[] c, double v) {
        double x = v - c[1];
        return Math.abs(x) < 1e-7 ? c[0] * c[2] : c[0] * x / (1 - StrictMath.exp(-x / c[2]));
    }

    /** {@code A (B − E) / (1 − e^((E − B)/C))}. */
    private static double f2(double[] c, double v) {
        double x = c[1] - v;
        return Math.abs(x) < 1e-7 ? c[0] * c[2] : c[0] * x / (1 - StrictMath.exp(-x / c[2]));
    }

    /** Reversal potential (mV) of a channel with selectivity {@code sel} for Na⁺ (the rest, K⁺). */
    private static double reversal(double rtF, double sel) {
        return rtF * StrictMath.log((sel * NA_O + (1 - sel) * K_O) / (sel * NA_I + (1 - sel) * K_I));
    }
}
