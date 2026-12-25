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
 * <p><b>Integration.</b> The gates advance by exponential Euler, the exact solution of x' = (x∞ − x)/τ
 * with v frozen in the step, which is what the method {@code cnexp} of the two mechanisms does. The
 * potentials advance by 4th-order Runge-Kutta, as in the original ReMoto, with the gates frozen inside the
 * step. The dendrite is integrated first, with the potential of the soma of the step before, and then the
 * soma, with the dendrite already updated.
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

    private final MembraneSettings settings;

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
        m = steadyState(alphaM(0), betaM(0));
        h = steadyState(alphaH(0), betaH(0));
        p = steadyState(alphaP(0), betaP(0));
        n = steadyState(alphaN(0), betaN(0));
        r = steadyState(alphaR(0), rInact);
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

    @Override
    public void stepDendrite(double t) {
        caL = advanceGate(caL, lInf(vd), lTau);

        double k1 = dVdDt(t, saturate(vd));
        double k2 = dVdDt(t + settings.stepByTwo(), saturate(vd + settings.stepByTwo() * k1));
        double k3 = dVdDt(t + settings.stepByTwo(), saturate(vd + settings.stepByTwo() * k2));
        double k4 = dVdDt(t + settings.step(), saturate(vd + settings.step() * k3));
        vd = saturate(vd + settings.stepBySix() * (k1 + 2 * k2 + 2 * k3 + k4));
    }

    @Override
    public boolean stepSoma(double t) {
        advanceSomaGates(vs);

        double vsBefore = vs;
        double k1 = dVsDt(t, saturate(vs));
        double k2 = dVsDt(t + settings.stepByTwo(), saturate(vs + settings.stepByTwo() * k1));
        double k3 = dVsDt(t + settings.stepByTwo(), saturate(vs + settings.stepByTwo() * k2));
        double k4 = dVsDt(t + settings.step(), saturate(vs + settings.step() * k3));
        vs = saturate(vs + settings.stepBySix() * (k1 + 2 * k2 + 2 * k3 + k4));

        if (vs < vTraubSoma + REARM_LEVEL) {
            armed = true;
        }
        double level = vTraubSoma + SPIKE_LEVEL;
        if (!(armed && vsBefore < level && vs >= level)) {
            return false;
        }
        armed = false;
        // the crossing, interpolated inside the step as in the pulse model
        double instant = t + settings.step() * (level - vsBefore) / (vs - vsBefore);
        if (instant < tSomaSpike + settings.motoneuronSomaRefractoryPeriod()) {
            return false;
        }
        somaSpikeTime = instant;
        return true;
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

    private void advanceSomaGates(double v) {
        m = advanceGateFromRates(m, alphaM(v), betaM(v));
        h = advanceGateFromRates(h, alphaH(v), betaH(v));
        p = advanceGateFromRates(p, alphaP(v), betaP(v));
        n = advanceGateFromRates(n, alphaN(v), betaN(v));
        r = advanceGateFromRates(r, alphaR(v), rInact);
    }

    /** Euler exponencial a partir de α e β: exato para v congelado no passo. */
    private double advanceGateFromRates(double gate, double alpha, double beta) {
        double sum = alpha + beta;
        if (sum <= 0) {
            return gate;
        }
        return advanceGate(gate, alpha / sum, 1 / sum);
    }

    /** Euler exponencial a partir de x∞ e τ. */
    private double advanceGate(double gate, double inf, double tau) {
        if (tau <= 0) {
            return inf;
        }
        return inf + (gate - inf) * StrictMath.exp(-settings.step() / tau);
    }

    private static double steadyState(double alpha, double beta) {
        double sum = alpha + beta;
        return sum <= 0 ? 0 : alpha / sum;
    }

    private double dVdDt(double t, double v) {
        double iIonic = gCaLBar * caL * settings.gammaCa() * persistentModulation * (eCaL - v);

        double iSynaptic = 0;
        if (dendExcit != null) {
            iSynaptic += dendExcit.current(t, v);
        }
        if (dendInhib != null) {
            iSynaptic += dendInhib.current(t, v);
        }

        double iSoma = gCoupling * (vs - v);
        double iLeak = gLeakDend * (E0 - v);
        double iInjected = injected(dendriteInjection, t);

        return (iIonic + iSynaptic + iSoma + iLeak + iInjected) / capacitanceDend;
    }

    private double dVsDt(double t, double v) {
        double gNa = gNaBar * m * m * m * h;
        double gNap = gNapBar * persistentModulation * p * p * p;
        double gKf = gKfBar * n * n * n * n;
        double gKs = gKsBar * r * r;

        double iIonic = (gNa + gNap) * (eNa - v) + (gKf + gKs) * (eK - v);

        double iSynaptic = 0;
        if (somaExcit != null) {
            iSynaptic += somaExcit.current(t, v);
        }
        if (somaInhib != null) {
            iSynaptic += somaInhib.current(t, v);
        }

        double iDendrite = gCoupling * (vd - v);
        double iLeak = gLeakSoma * (E0 - v);
        double iInjected = injected(somaInjection, t);

        return (iIonic + iSynaptic + iDendrite + iLeak + iInjected) / capacitanceSoma;
    }

    // --- the rates, in the form of napp.mod and caL.mod of MyoGen ---------------------------

    private double alphaM(double v) {
        return M_ALPHA_A * vtrap(M_ALPHA_V - (v - vTraubSoma), M_ALPHA_K);
    }

    private double betaM(double v) {
        return M_BETA_A * vtrap((v - vTraubSoma) - M_BETA_V, M_BETA_K);
    }

    private double alphaH(double v) {
        return H_ALPHA_A * StrictMath.exp((H_ALPHA_V - (v - vTraubSoma)) / H_ALPHA_TAU);
    }

    private double betaH(double v) {
        return H_BETA_A / (StrictMath.exp((H_BETA_V - (v - vTraubSoma)) / H_BETA_K) + 1);
    }

    private double alphaP(double v) {
        return P_ALPHA_A * vtrap(P_ALPHA_V - (v - vTraubSoma), P_ALPHA_K);
    }

    private double betaP(double v) {
        return P_BETA_A * vtrap((v - vTraubSoma) - P_BETA_V, P_BETA_K);
    }

    private double alphaN(double v) {
        return N_ALPHA_A * vtrap(N_ALPHA_V - (v - vTraubSoma), N_ALPHA_K);
    }

    private double betaN(double v) {
        return N_BETA_A * StrictMath.exp((N_BETA_V - (v - vTraubSoma)) / N_BETA_TAU);
    }

    private double alphaR(double v) {
        return R_ALPHA_A / (StrictMath.exp((rAlphaV - (v - vTraubSoma)) / R_ALPHA_K) + 1);
    }

    private double lInf(double v) {
        return 1 / (StrictMath.exp(-((v - vTraubDend) - L_HALF)) + 1);
    }

    /** Keeps the 0 out of the denominator of the rates, as the function of the same name of napp.mod. */
    static double vtrap(double x, double y) {
        if (Math.abs(x / y) < 1e-6) {
            return y * (1 - x / y / 2);
        }
        return x / (StrictMath.exp(x / y) - 1);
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

    public void setLTau(double tau) {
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
