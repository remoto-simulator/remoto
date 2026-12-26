package br.remoto.core.model.neuron;

import br.remoto.core.model.synapse.SynapseGroup;

import java.util.function.DoubleUnaryOperator;

/**
 * A motoneuron of two compartments with continuous kinetics: the topology of {@link MotoneuronMembrane},
 * a soma and a dendrite that are coupled, with the ionic conductances given by Hodgkin-Huxley gates
 * integrated at each step, instead of the pulses of fixed duration of Destexhe (1997).
 *
 * <p>The soma has five gates: the activation and the inactivation of the fast sodium (m³h), the
 * persistent sodium (p³), the fast potassium (n⁴) and the slow potassium (r²). The dendrite has the gate
 * L of the L-type calcium, whose conductance is scaled by the gain of neuromodulation γ. What sets it
 * apart from the pulse model is that the persistent current is a state of the membrane, and not an event
 * started by the threshold of the soma: the plateau potentials and the bistability come from it.
 *
 * <p><b>Where the equations come from.</b> From two mechanisms of the MyoGen simulator (Sîmpetru et al.,
 * 2026, doi:10.1038/s41467-026-79273-3; https://github.com/NsquaredLab/MyoGen), whose use the NER Lab
 * authorized (issue #11): {@code napp.mod}, the five gates of the soma, and {@code caL.mod}, the gate of
 * the dendrite, both in {@code myogen/simulator/nmodl_files}. The constants of the rates are the ones of
 * those files. The default potentials of this class, and the range of the persistent sodium, are the
 * ones of the parameter set that MyoGen calls NERLab, the block {@code nerlab} of
 * {@code myogen/config/alpha_mn_default.yaml}. The three files were compared with this class on
 * 2026-12-23, at the last commit that had changed each one: {@code napp.mod} at ab3016750a,
 * {@code caL.mod} at 9ce9398819 and {@code alpha_mn_default.yaml} at 30f9b9a363. Section 43 of the model
 * notes has what ReMoto changed and what is not known.
 *
 * <p><b>Units.</b> Those of the rest of ReMoto: potentials measured from rest (mV), conductances in µS,
 * capacitances in nF and currents in nA. The NERLab set measures the potentials from rest too, with E_Na
 * 120, E_K −10 and the leak reversing at rest.
 *
 * <p><b>Integration</b> (engine {@code jst1}). The two potentials and the six gates advance together, by 4th-order
 * Runge-Kutta, and during an action potential the step is divided in {@link #SPIKE_PARTS}. Until {@code jst1} they took turns:
 * the gates with the potential frozen in the step, by exponential Euler, as the method {@code cnexp} of the two mechanisms does,
 * and the dendrite before the soma. Each action potential then came out a little off its time, and the errors added up: up
 * to 20 ms in 2 s at the step of 0.05 ms, against 0.04 ms now (section 43.2 of the model notes).
 *
 * <p><b>Firing.</b> Here the dynamics make the action potential, so {@link #fireSoma(double)} only keeps
 * the instant, for what looks after the axon and the collisions, and
 * {@link #checkPersistentInwardCurrent(double)} does nothing: the PIC is continuous.
 *
 * <p><b>A spike is an action potential</b> (engine {@code ap1}). The soma reports one when its
 * potential crosses {@link #SPIKE_LEVEL} upwards, outside the refractory period, and not again
 * until it has repolarised below {@link #REARM_LEVEL}. An action potential that the kinetics
 * produce inside the refractory period is not reported. The threshold of the neuron, which in the pulse model
 * is what opens the sodium and potassium pulses, opens nothing here and is not read. Until
 * {@code ap1} it was the level of detection, and by level only ({@code vs > threshold}): in a
 * small motoneuron (threshold of 12.5 mV) the soma passes that value in a slow rise, tens of
 * milliseconds before the action potential takes off or without it taking off at all, and while
 * it stayed above it a spike was reported every refractory period, 200 per second, each one
 * going down the axon and adding a twitch.
 */
public final class ContinuousMotoneuronMembrane implements MotoneuronMembraneModel {

    /** Potencial de repouso, referência das fugas (mV). Como em {@link SpinalMembrane}. */
    private static final double E0 = 0.0;
    /** Limite inferior do potencial (mV). */
    private static final double P0 = -16.0;
    /** Limite superior do potencial (mV), que é também o potencial de equilíbrio do sódio. */
    private static final double ESE = 120.0;
    /** "Nenhum disparo ainda". */
    private static final double NEVER = -1_000_000;
    /**
     * The level, above {@link #vTraubSoma}, whose upward crossing is an action potential (mV): the
     * half-voltage of the closing of the fast sodium activation and of its inactivation
     * ({@link #M_BETA_V}, {@link #H_BETA_V}). A plateau held by the persistent currents stays far
     * below it (under 20 mV in the soleus of the public scenario) and an action potential passes
     * it (peaks of 60 to 85 mV there).
     */
    static final double SPIKE_LEVEL = 40.0;
    /**
     * The level, above {@link #vTraubSoma}, below which the soma must come before another spike is
     * reported (mV): half of {@link #SPIKE_LEVEL}. Under a current strong enough to block it, the
     * soma settles between 36 and 41 mV, at the level of detection itself, and the synaptic input
     * moving it across that level is not firing; an action potential repolarises below 15 mV.
     */
    static final double REARM_LEVEL = SPIKE_LEVEL / 2;

    // The constants of the rates α and β, those of napp.mod of MyoGen; the potentials are from rest.
    private static final double M_ALPHA_A = 0.64, M_ALPHA_V = 15.0, M_ALPHA_K = 4.0;
    private static final double M_BETA_A = 0.56, M_BETA_V = 40.0, M_BETA_K = 5.0;
    private static final double H_ALPHA_A = 0.928, H_ALPHA_V = 17.0, H_ALPHA_TAU = 18.0;
    private static final double H_BETA_A = 9.0, H_BETA_V = 40.0, H_BETA_K = 5.0;
    private static final double P_ALPHA_A = 0.64, P_ALPHA_V = 5.0, P_ALPHA_K = 4.0;
    private static final double P_BETA_A = 0.56, P_BETA_V = 30.0, P_BETA_K = 5.0;
    private static final double N_ALPHA_A = 0.08, N_ALPHA_V = 15.0, N_ALPHA_K = 7.0;
    private static final double N_BETA_A = 2.0, N_BETA_V = 10.0, N_BETA_TAU = 40.0;
    private static final double R_ALPHA_A = 3.5, R_ALPHA_K = 4.0;
    /** Default half-activation of the opening rate of the slow potassium gate (mV). */
    public static final double R_ALPHA_V = 55.0;
    /** Half-activation of the gate L, above {@link #vTraubDend} (mV), as in caL.mod of MyoGen. */
    private static final double L_HALF = -30.0;

    // What the rates that share a slope have in common: exp((V - v)/K) = exp(V/K) exp(-v/K)
    private static final double M_ALPHA_E = StrictMath.exp(M_ALPHA_V / M_ALPHA_K);
    private static final double P_ALPHA_E = StrictMath.exp(P_ALPHA_V / P_ALPHA_K);
    private static final double M_BETA_E = StrictMath.exp(-M_BETA_V / M_BETA_K);
    private static final double P_BETA_E = StrictMath.exp(-P_BETA_V / P_BETA_K);
    private static final double H_BETA_E = StrictMath.exp(H_BETA_V / H_BETA_K);

    /**
     * The soma above this level over {@link #vTraubSoma} (mV), or moving faster than this (mV/ms), is in an action potential.
     * Between two of them a soma that fires stays below both.
     */
    private static final double FAST_LEVEL = 20.0, FAST_SLOPE = 5.0;
    /** How many parts a step has during an action potential, at {@link #LONGEST_PART} or less. */
    private static final int SPIKE_PARTS = 3;
    /**
     * The longest step taken in one part out of an action potential (ms), the default step of the scenarios. This method is
     * unstable at a step above 2.8 over the rate of the fastest gate, and near {@link #P0} the sodium closes at 31 per ms: 0.09 ms.
     */
    private static final double LONGEST_PART = 0.05;
    /** The shortest time constant of the calcium gate (ms): {@link #LONGEST_PART} over 2.5, below the 2.8 of the method. */
    private static final double SHORTEST_L_TAU = 0.02;

    // The place of each variable in the arrays of the integration
    private static final int VS = 0, VD = 1, M = 2, H = 3, P = 4, N = 5, R = 6, L = 7, STATES = 8;

    private final MembraneSettings settings;

    /** The variables at the start of the step and at the stage under evaluation. */
    private final double[] y = new double[STATES], stage = new double[STATES];
    /** The derivatives of the four stages. */
    private final double[] k1 = new double[STATES], k2 = new double[STATES], k3 = new double[STATES], k4 = new double[STATES];
    // The rates of the gates of the soma at the last potential given to rates()
    private double alphaM, betaM, alphaH, betaH, alphaP, betaP, alphaN, betaN, alphaR;

    // Soma
    private double vs;
    private double capacitanceSoma;
    private double gLeakSoma;
    private double threshold;
    private double somaSpikeTime;
    /** The soma has repolarised since the last action potential, and the next crossing is a spike. */
    private boolean armed = true;

    private double tSomaSpike;
    private double gNaBar;
    private double gNapBar;
    private double gKfBar;
    private double gKsBar;
    /** Half-activation of the opening rate of the slow potassium gate, above {@link #vTraubSoma} (mV). */
    private double rAlphaV = R_ALPHA_V;
    private double rAlphaE = StrictMath.exp(R_ALPHA_V / R_ALPHA_K);
    private double eNa = 120.0;
    private double eK = -10.0;
    private double vTraubSoma = 0.0;
    private double rInact = 0.05;
    private double m;
    private double h;
    private double p;
    private double n;
    private double r;

    // Dendrito
    private double vd;
    private double capacitanceDend;
    private double gLeakDend;
    private double gCoupling;
    private double thresholdCa;
    private double tDendritePIC;
    private double gCaLBar;
    /**
     * Scales the persistent sodium and the calcium current together (issue #108); 1 leaves them as
     * they are, and multiplying by it then gives the very same doubles.
     */
    private double persistentModulation = 1.0;
    private double eCaL = 140.0;
    private double vTraubDend = 35.0;
    private double lTau = 60.0;
    private double caL;

    private SynapseGroup dendExcit;
    private SynapseGroup dendInhib;
    private SynapseGroup somaExcit;
    private SynapseGroup somaInhib;

    private DoubleUnaryOperator somaInjection;
    private DoubleUnaryOperator dendriteInjection;

    public ContinuousMotoneuronMembrane(MembraneSettings settings) {
        this.settings = settings;
        reset();
    }

    /** Volta ao repouso: potenciais em 0 e comportas no estado estacionário desse potencial. */
    @Override
    public void reset() {
        tSomaSpike = NEVER;
        tDendritePIC = NEVER;
        armed = true;
        vs = 0;
        vd = 0;
        rates(0);
        m = steadyState(alphaM, betaM);
        h = steadyState(alphaH, betaH);
        p = steadyState(alphaP, betaP);
        n = steadyState(alphaN, betaN);
        r = steadyState(alphaR, rInact);
        caL = lInf(0);
    }

    /**
     * Registra o disparo do soma. Diferente do modelo de pulso, nada é aberto aqui: o potencial
     * de ação vem da própria cinética.
     */
    @Override
    public void fireSoma(double t) {
        tSomaSpike = t;
    }

    @Override
    public double somaSpikeTime() {
        return somaSpikeTime;
    }

    /**
     * Does nothing: the dendrite advances in {@link #stepSoma(double)}, together with the soma. Each one depends on
     * the other within the step, and to advance one first is an error that every action potential adds to the next.
     */
    @Override
    public void stepDendrite(double t) {
        // both compartments advance in stepSoma
    }

    @Override
    public boolean stepSoma(double t) {
        double step = settings.step();
        y[VS] = vs;
        y[VD] = vd;
        y[M] = m;
        y[H] = h;
        y[P] = p;
        y[N] = n;
        y[R] = r;
        y[L] = caL;
        derivatives(t, y, k1);
        boolean fast = vs > vTraubSoma + FAST_LEVEL || StrictMath.abs(k1[VS]) > FAST_SLOPE;
        int parts = (step <= LONGEST_PART ? 1 : (int) StrictMath.ceil(step / LONGEST_PART)) * (fast ? SPIKE_PARTS : 1);
        boolean fired = false;
        double from = t;
        for (int i = 1; i <= parts; i++) {
            double to = i == parts ? t + step : t + step * i / parts;
            if (i > 1) {
                derivatives(from, y, k1);
            }
            fired |= advance(from, step / parts, to);
            from = to;
        }
        return fired;
    }

    /**
     * Advances the two potentials and the six gates together by one step of 4th-order Runge-Kutta, from the derivatives
     * already in {@link #k1}.
     *
     * @return whether the soma fired, at the instant left in {@link #somaSpikeTime}
     */
    private boolean advance(double t, double step, double end) {
        double before = y[VS];
        derivatives(t + step / 2, stage(step / 2, k1), k2);
        derivatives(t + step / 2, stage(step / 2, k2), k3);
        derivatives(end, stage(step, k3), k4);
        for (int i = 0; i < STATES; i++) {
            y[i] += step / 6 * (k1[i] + 2 * k2[i] + 2 * k3[i] + k4[i]);
        }
        y[VS] = saturate(y[VS]);
        y[VD] = saturate(y[VD]);
        vs = y[VS];
        vd = y[VD];
        m = y[M];
        h = y[H];
        p = y[P];
        n = y[N];
        r = y[R];
        caL = y[L];

        if (vs < vTraubSoma + REARM_LEVEL) {
            armed = true;
        }
        double level = vTraubSoma + SPIKE_LEVEL;
        if (!(armed && before < level && vs >= level)) {
            return false;
        }
        armed = false;
        // the crossing, interpolated inside the step as in the pulse model
        double instant = t + step * (level - before) / (vs - before);
        if (instant < tSomaSpike + settings.motoneuronSomaRefractoryPeriod()) {
            return false;
        }
        somaSpikeTime = instant;
        return true;
    }

    private double[] stage(double dt, double[] k) {
        for (int i = 0; i < STATES; i++) {
            stage[i] = y[i] + dt * k[i];
        }
        return stage;
    }

    /**
     * The derivatives {@code k} of the eight variables {@code x} at the instant {@code t}. The synapses ask that it does not go back;
     * it can do so by a rounding, from the end of a step to the start of the next, and no event is lost or repeated.
     */
    private void derivatives(double t, double[] x, double[] k) {
        double soma = saturate(x[VS]);
        double dend = saturate(x[VD]);
        rates(soma);
        k[VS] = dVsDt(t, soma, dend, x);
        k[VD] = dVdDt(t, soma, dend, x[L]);
        k[M] = alphaM * (1 - x[M]) - betaM * x[M];
        k[H] = alphaH * (1 - x[H]) - betaH * x[H];
        k[P] = alphaP * (1 - x[P]) - betaP * x[P];
        k[N] = alphaN * (1 - x[N]) - betaN * x[N];
        k[R] = alphaR * (1 - x[R]) - rInact * x[R];
        k[L] = (lInf(dend) - x[L]) / lTau;
    }

    /** Não faz nada: a corrente persistente é contínua, não um evento. */
    @Override
    public void checkPersistentInwardCurrent(double t) {
        // sem efeito neste modelo
    }

    /**
     * Registra o instante, para quem acompanha a PIC de fora. A corrente em si segue a comporta L
     * e não é iniciada por evento.
     */
    @Override
    public void startPersistentInwardCurrent(double t) {
        tDendritePIC = t;
    }

    private static double steadyState(double alpha, double beta) {
        double sum = alpha + beta;
        return sum <= 0 ? 0 : alpha / sum;
    }

    private double dVdDt(double t, double soma, double v, double gate) {
        double iIonic = gCaLBar * gate * settings.gammaCa() * persistentModulation * (eCaL - v);

        double iSynaptic = 0;
        if (dendExcit != null) {
            iSynaptic += dendExcit.current(t, v);
        }
        if (dendInhib != null) {
            iSynaptic += dendInhib.current(t, v);
        }

        double iSoma = gCoupling * (soma - v);
        double iLeak = gLeakDend * (E0 - v);
        double iInjected = injected(dendriteInjection, t);

        return (iIonic + iSynaptic + iSoma + iLeak + iInjected) / capacitanceDend;
    }

    private double dVsDt(double t, double v, double dend, double[] x) {
        double gNa = gNaBar * x[M] * x[M] * x[M] * x[H];
        double gNap = gNapBar * persistentModulation * x[P] * x[P] * x[P];
        double gKf = gKfBar * x[N] * x[N] * x[N] * x[N];
        double gKs = gKsBar * x[R] * x[R];

        double iIonic = (gNa + gNap) * (eNa - v) + (gKf + gKs) * (eK - v);

        double iSynaptic = 0;
        if (somaExcit != null) {
            iSynaptic += somaExcit.current(t, v);
        }
        if (somaInhib != null) {
            iSynaptic += somaInhib.current(t, v);
        }

        double iDendrite = gCoupling * (dend - v);
        double iLeak = gLeakSoma * (E0 - v);
        double iInjected = injected(somaInjection, t);

        return (iIonic + iSynaptic + iDendrite + iLeak + iInjected) / capacitanceSoma;
    }

    // --- the rates, in the form of napp.mod and caL.mod of MyoGen ---------------------------

    /**
     * The rates of the five gates of the soma at the potential {@code vSoma}. Three of them have the slope of 4 mV and three
     * that of 5 mV, and each three share one exponential, which is what takes the time.
     */
    private void rates(double vSoma) {
        double v = vSoma - vTraubSoma;
        double falling = StrictMath.exp(-v / M_ALPHA_K);
        double rising = StrictMath.exp(v / M_BETA_K);
        alphaM = M_ALPHA_A * vtrap(M_ALPHA_V - v, M_ALPHA_K, falling * M_ALPHA_E);
        alphaP = P_ALPHA_A * vtrap(P_ALPHA_V - v, P_ALPHA_K, falling * P_ALPHA_E);
        alphaR = R_ALPHA_A / (falling * rAlphaE + 1);
        betaM = M_BETA_A * vtrap(v - M_BETA_V, M_BETA_K, rising * M_BETA_E);
        betaP = P_BETA_A * vtrap(v - P_BETA_V, P_BETA_K, rising * P_BETA_E);
        betaH = H_BETA_A / (H_BETA_E / rising + 1);
        alphaH = H_ALPHA_A * StrictMath.exp((H_ALPHA_V - v) / H_ALPHA_TAU);
        alphaN = N_ALPHA_A * vtrap(N_ALPHA_V - v, N_ALPHA_K);
        betaN = N_BETA_A * StrictMath.exp((N_BETA_V - v) / N_BETA_TAU);
    }

    private double lInf(double v) {
        return 1 / (StrictMath.exp(-((v - vTraubDend) - L_HALF)) + 1);
    }

    static double vtrap(double x, double y) {
        return vtrap(x, y, StrictMath.exp(x / y));
    }

    /** x / (exp(x/y) - 1), whose exponential is {@code exp}, with the 0 kept out of the denominator as in napp.mod. */
    private static double vtrap(double x, double y, double exp) {
        if (StrictMath.abs(x / y) < 1e-6) {
            return y * (1 - x / y / 2);
        }
        return x / (exp - 1);
    }

    private static double saturate(double v) {
        if (v < P0) {
            return P0;
        } else if (v > ESE) {
            return ESE;
        }
        return v;
    }

    private static double injected(DoubleUnaryOperator injection, double t) {
        return injection == null ? 0 : injection.applyAsDouble(t);
    }

    // --- estado das comportas, para teste e para os sinais gravados ------------------------

    /** Ativação do sódio rápido. */
    public double gateM() {
        return m;
    }

    /** Inativação do sódio rápido. */
    public double gateH() {
        return h;
    }

    /** Ativação do sódio persistente. */
    public double gateP() {
        return p;
    }

    /** Ativação do potássio rápido. */
    public double gateN() {
        return n;
    }

    /** Ativação do potássio lento. */
    public double gateR() {
        return r;
    }

    /** Ativação do cálcio tipo L no dendrito. */
    public double gateL() {
        return caL;
    }

    /** Condutância do sódio rápido no último passo (µS). */
    public double gNa() {
        return gNaBar * m * m * m * h;
    }

    /** Condutância do sódio persistente no último passo (µS). */
    public double gNap() {
        return gNapBar * persistentModulation * p * p * p;
    }

    /** Condutância do potássio rápido no último passo (µS). */
    public double gKf() {
        return gKfBar * n * n * n * n;
    }

    /** Condutância do potássio lento no último passo (µS). */
    public double gKs() {
        return gKsBar * r * r;
    }

    /** Condutância do cálcio tipo L já escalada por γ (µS). */
    public double gCaL() {
        return gCaLBar * caL * settings.gammaCa() * persistentModulation;
    }

    @Override
    public double calciumConductance() {
        return gCaL();
    }

    // --- acessores ------------------------------------------------------------------------

    @Override
    public void setInjection(DoubleUnaryOperator soma, DoubleUnaryOperator dendrite) {
        this.somaInjection = soma;
        this.dendriteInjection = dendrite;
    }

    @Override
    public double vs() {
        return vs;
    }

    @Override
    public void setVs(double vs) {
        this.vs = vs;
    }

    @Override
    public double capacitanceSoma() {
        return capacitanceSoma;
    }

    @Override
    public void setCapacitanceSoma(double c) {
        this.capacitanceSoma = c;
    }

    @Override
    public double gLeakSoma() {
        return gLeakSoma;
    }

    @Override
    public void setGLeakSoma(double g) {
        this.gLeakSoma = g;
    }

    @Override
    public double threshold() {
        return threshold;
    }

    @Override
    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }

    @Override
    public double tSomaSpike() {
        return tSomaSpike;
    }

    @Override
    public void setTSomaSpike(double t) {
        this.tSomaSpike = t;
    }

    @Override
    public double vd() {
        return vd;
    }

    @Override
    public void setVd(double vd) {
        this.vd = vd;
    }

    @Override
    public double capacitanceDend() {
        return capacitanceDend;
    }

    @Override
    public void setCapacitanceDend(double c) {
        this.capacitanceDend = c;
    }

    @Override
    public double gLeakDend() {
        return gLeakDend;
    }

    @Override
    public void setGLeakDend(double g) {
        this.gLeakDend = g;
    }

    @Override
    public double gCoupling() {
        return gCoupling;
    }

    @Override
    public void setGCoupling(double g) {
        this.gCoupling = g;
    }

    @Override
    public double thresholdCa() {
        return thresholdCa;
    }

    @Override
    public void setThresholdCa(double t) {
        this.thresholdCa = t;
    }

    @Override
    public double tDendritePIC() {
        return tDendritePIC;
    }

    @Override
    public void setTDendritePIC(double t) {
        this.tDendritePIC = t;
    }

    @Override
    public SynapseGroup dendExcit() {
        return dendExcit;
    }

    @Override
    public void setDendExcit(SynapseGroup g) {
        this.dendExcit = g;
    }

    @Override
    public SynapseGroup dendInhib() {
        return dendInhib;
    }

    @Override
    public void setDendInhib(SynapseGroup g) {
        this.dendInhib = g;
    }

    @Override
    public SynapseGroup somaExcit() {
        return somaExcit;
    }

    @Override
    public void setSomaExcit(SynapseGroup g) {
        this.somaExcit = g;
    }

    @Override
    public SynapseGroup somaInhib() {
        return somaInhib;
    }

    @Override
    public void setSomaInhib(SynapseGroup g) {
        this.somaInhib = g;
    }

    /** Condutância máxima do sódio rápido (µS). */
    public double gNaBar() {
        return gNaBar;
    }

    public void setGNaBar(double g) {
        this.gNaBar = g;
    }

    @Override
    public double persistentModulation() {
        return persistentModulation;
    }

    @Override
    public void setPersistentModulation(double factor) {
        this.persistentModulation = factor;
    }

    /** Condutância máxima do sódio persistente (µS), sem a modulação. */
    public double gNapBar() {
        return gNapBar;
    }

    public void setGNapBar(double g) {
        this.gNapBar = g;
    }

    /** Condutância máxima do potássio rápido (µS). */
    public double gKfBar() {
        return gKfBar;
    }

    public void setGKfBar(double g) {
        this.gKfBar = g;
    }

    /** Condutância máxima do potássio lento (µS). */
    public double gKsBar() {
        return gKsBar;
    }

    public void setGKsBar(double g) {
        this.gKsBar = g;
    }

    /**
     * The potential, above the reference of the gates, at which the opening rate of the slow
     * potassium gate is half its maximum (mV); {@value #R_ALPHA_V} in MyoGen, where the equations of
     * this membrane come from. A lower value makes the conductance behind the afterhyperpolarization
     * open at lower potentials (issue #90).
     */
    public double slowPotassiumActivation() {
        return rAlphaV;
    }

    public void setSlowPotassiumActivation(double mV) {
        this.rAlphaV = mV;
        this.rAlphaE = StrictMath.exp(mV / R_ALPHA_K);
    }

    /** Condutância máxima do cálcio tipo L no dendrito (µS). */
    public double gCaLBar() {
        return gCaLBar;
    }

    public void setGCaLBar(double g) {
        this.gCaLBar = g;
    }

    /** Potencial de equilíbrio do sódio (mV acima do repouso). */
    public double eNa() {
        return eNa;
    }

    public void setENa(double e) {
        this.eNa = e;
    }

    /** Potencial de equilíbrio do potássio (mV em relação ao repouso). */
    public double eK() {
        return eK;
    }

    public void setEK(double e) {
        this.eK = e;
    }

    /** Potencial de equilíbrio do cálcio (mV acima do repouso). */
    public double eCaL() {
        return eCaL;
    }

    public void setECaL(double e) {
        this.eCaL = e;
    }

    /** Deslocamento de potencial das taxas do soma (mV). */
    public double vTraubSoma() {
        return vTraubSoma;
    }

    public void setVTraubSoma(double v) {
        this.vTraubSoma = v;
    }

    /** Deslocamento de potencial da comporta L (mV). */
    public double vTraubDend() {
        return vTraubDend;
    }

    public void setVTraubDend(double v) {
        this.vTraubDend = v;
    }

    /** Constante de tempo da comporta L (ms). */
    public double lTau() {
        return lTau;
    }

    /** At least {@value #SHORTEST_L_TAU} ms: with less the gate is unstable in a part of {@link #LONGEST_PART}. */
    public void setLTau(double tau) {
        if (!(tau >= SHORTEST_L_TAU)) {
            throw new IllegalArgumentException("the time constant of the calcium gate must be " + SHORTEST_L_TAU + " ms or more: " + tau);
        }
        this.lTau = tau;
    }

    /** Taxa de inativação do potássio lento (1/ms). */
    public double rInact() {
        return rInact;
    }

    public void setRInact(double rate) {
        this.rInact = rate;
    }
}
