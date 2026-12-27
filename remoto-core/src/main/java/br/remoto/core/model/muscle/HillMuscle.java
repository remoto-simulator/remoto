package br.remoto.core.model.muscle;

import br.remoto.core.model.ModelStoppedException;
import br.remoto.core.model.random.Rng;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * Hill-type muscle: a contractile element with force-length and force-velocity relations of its own
 * for slow (S) and fast (F) fibres, a parallel elastic element and viscosity, in series with the
 * tendon and with a pennation angle; the activation of each type comes from the twitches of the motor
 * units, normalized by the maximal force.
 *
 * <p>The dynamics of the muscle advances by semi-implicit Euler since the engine {@code hill1}; the
 * original computed the four stages of Runge-Kutta, advanced by explicit Euler (k1 alone) and stored
 * the force and the acceleration of the 4th stage, which is unstable above ~43% of activation in the
 * soleus (see {@link #calculateVelocityAndLength}).
 *
 * <p>Faithful to the original ReMoto:
 * <ul>
 *   <li>at each step it creates a generator derived from {@link Rng} that it does not use (the draw
 *   changes the random sequence of the rest of the simulation);</li>
 *   <li>the initial length is fixed for each muscle (the ankle at 3 degrees).</li>
 * </ul>
 */
public final class HillMuscle {

    static final double EPS0_M = 0.50;

    static final double MAXIMUM_VELOCITY_S = -7.88;
    static final double MAXIMUM_VELOCITY_F = -9.15;

    static final double AV0_S = -4.7;
    static final double AV1_S = 8.41;
    static final double AV2_S = -5.34;
    static final double BV_S = 0.35;
    static final double AV0_F = -1.53;
    static final double AV1_F = 0;
    static final double AV2_F = 0;
    static final double BV_F = 0.69;
    static final double CV0_S = 5.88;
    static final double CV1_S = 0;
    static final double CV0_F = -5.70;
    static final double CV1_F = 9.18;

    static final double B_S = 2.3;
    static final double W_S = 1.12;
    static final double P_S = 1.62;

    static final double B_F = 1.55;
    static final double W_F = 0.75;
    static final double P_F = 2.12;

    /** Parameters of HILL_TYPE_MUSCULOTENDON_PARAMETERS of a muscle. */
    public record Parameters(double optimalLength, double pennationAngle, double slackTendonLength,
            double maximumMuscleForce, double muscleMass, double viscosityCoeficient,
            double elasticCoeficientOfParallelElement) {
    }

    private final String cdMuscle;
    private final MotorUnit[] units;
    private final MotorUnit[] picked;
    private final AlphaTwitch[] activationFunction;
    private final double twitchStep;
    private final DoubleSupplier tendonForce;

    private final double step;
    private final double optimalLength;
    private final double pennationAngleAtOptimalLength;
    private final double slackTendonLength;
    private final double maximumMuscleForce;
    private final double mass;
    private final double skP;
    private final double sdP;

    private double forceParallelElement;
    private double forceViscousElement;
    private double forceActiveSType;
    private double forceActiveFType;

    // The short-range stiffness (scenario settings "hillShortRangeStiffness", issue #144): gamma = 0
    // means none, as in the original
    private double srsGamma;
    private double srsCriticalStretch;
    private double srsRelaxation;
    private double srsReferenceLength = Double.NaN;
    private double forceShortRange;

    // The compression of the thick filaments (scenario settings "hillCompression", issue #209): a
    // strength of 0 means none, as in the original
    private double compressionStrength;
    private double compressionRate;
    private double compressionLength;
    private double forceCompression;

    private double activationNormSType;
    private double activationNormFType;
    private double activationNorm;

    // The activation of ReMoto_AIDP (scenario settings "hillActivation", issue #88): the twitch of
    // Raikova and Aladjov of each unit, by its index; null for the twitch of the original
    private double[] raikovaK;
    private double[] raikovaLogP;
    private double[] raikovaM;
    private int[] raikovaFirst;
    private int[] raikovaNext;

    private double length;
    private double lengthNorm;
    private double pennationAngle;
    private double velocity = 0;
    private double acceleration = 0;
    private boolean fortranAcceleration;
    private double stretchVelocity = 0;
    private double stretchAcceleration = 0;
    private double force;
    private double forceNorm;

    /**
     * @param units the units of the muscle, in the order of the configuration
     * @param twitchStep the step at which the twitches are sampled (ms), that of the motoneurons
     * @param step the step of the simulation (ms)
     * @param tendonForce the force of the tendon in series (N), read at the previous step
     */
    public HillMuscle(String cdMuscle, MotorUnit[] units, Parameters parameters, double twitchStep, double step,
            DoubleSupplier tendonForce) {
        this.cdMuscle = Objects.requireNonNull(cdMuscle, "muscle");
        this.units = Objects.requireNonNull(units, "units");
        this.twitchStep = twitchStep;
        this.tendonForce = Objects.requireNonNull(tendonForce, "tendon force");

        this.activationFunction = new AlphaTwitch[units.length];
        for (int i = 0; i < units.length; i++) {
            activationFunction[i] = new AlphaTwitch();
        }
        this.picked = new MotorUnit[units.length];
        for (int i = 0; i < units.length; i++) {
            picked[i] = unitWithCd(units[i].cd());
        }

        this.step = step / 1000;
        this.optimalLength = parameters.optimalLength();
        this.pennationAngleAtOptimalLength = parameters.pennationAngle() * Math.PI / 180;
        this.slackTendonLength = parameters.slackTendonLength();
        this.maximumMuscleForce = parameters.maximumMuscleForce();
        this.mass = parameters.muscleMass();
        this.skP = parameters.elasticCoeficientOfParallelElement();
        this.sdP = parameters.viscosityCoeficient();
    }

    private MotorUnit unitWithCd(String cd) {
        for (MotorUnit unit : units) {
            if (cd.equals(unit.cd())) {
                return unit;
            }
        }
        return null;
    }

    /**
     * Takes the activation of the Hill muscle of ReMoto_AIDP ({@code activationModel Raikova} in
     * {@code MuscularActivation.f90} and {@code MuscleHill.f90}), in place of the twitch of second
     * order of the original. Each spike of a unit adds {@code p·d^m·e^(−k·d)}, d being the time since
     * the spike, while d is under 10 half relaxations of the unit, with k, p and m taken from its
     * contraction time Tc and its half relaxation time Thr so that the twitch peaks at 1 at Tc:
     * {@code k = ln 2/(−Tc·ln(Thr/Tc) + Thr − Tc)}, {@code m = k·Tc},
     * {@code p = exp(−k·Tc·(ln Tc − 1))}. The sum goes through the saturation
     * {@code 2/(1 + e^(−b·sum)) − 1} with the b of Raikova, and the activation of each type is
     * {@code Σ saturation·gpeak·twTet / Σ gpeak·twTet} with the peak and the twitch–tetanus ratio
     * of Raikova; in the Fortran the peak is that of the twitch of second order, the default of the
     * peak of Raikova here. To be called before the first step.
     */
    public void setRaikovaActivation(boolean raikova) {
        if (!raikova) {
            raikovaK = raikovaLogP = raikovaM = null;
            raikovaFirst = raikovaNext = null;
            return;
        }
        raikovaK = new double[units.length];
        raikovaLogP = new double[units.length];
        raikovaM = new double[units.length];
        raikovaFirst = new int[units.length];
        raikovaNext = new int[units.length];
        for (MotorUnit unit : units) {
            double tc = unit.tpeakRaikova();
            double thr = unit.tHalfRaikova();
            int i = unit.index() - 1;
            raikovaK[i] = StrictMath.log(2) / (-tc * StrictMath.log(thr / tc) + thr - tc);
            raikovaM[i] = raikovaK[i] * tc;
            raikovaLogP[i] = -raikovaK[i] * tc * (StrictMath.log(tc) - 1);
        }
    }

    /** Whether the activation is that of ReMoto_AIDP, with the twitch of Raikova. */
    public boolean raikovaActivation() {
        return raikovaK != null;
    }

    /**
     * Takes the short-range stiffness of the cross-bridges, which the original did not have (scenario
     * settings "hillShortRangeStiffness", issue #144): a force in parallel with the active element,
     * {@code γ·F_act·(l − l_ref)/l_opt}, with {@code F_act = (a_S·f_L,S + a_F·f_L,F)·F_max} the active
     * force at this length with no force–velocity, after De Groote, Allen and Ting (2017, J Biomech
     * 55:71, Eq. 3), whose γ = 280 and critical stretch 5.7×10⁻³ of the optimal length come from
     * Getz, Cooke and Lehman (1998). As in the source, there is no force in shortening, and past the
     * critical stretch the force stays at its limit. The source gives the force only for a stretch
     * from the length before a perturbation; the reference length is this implementation's: it starts
     * at the length of the fiber, follows it with the time constant {@code relaxationMs}, so that a
     * held or slow change of length leaves no force, never goes above it (in shortening the
     * compressed cross-bridges give no force and others attach at the new length), and never falls
     * more than the critical stretch below it (the cross-bridges stretched past it let go and others
     * attach). To be called before the first step; gamma 0 takes it off.
     *
     * @param gamma           the stiffness over the active force, per optimal length (dimensionless)
     * @param criticalStretch the stretch, over the optimal length, past which the force stops growing
     * @param relaxationMs    the time constant with which the reference length follows the fiber (ms)
     */
    public void setShortRangeStiffness(double gamma, double criticalStretch, double relaxationMs) {
        this.srsGamma = gamma;
        this.srsCriticalStretch = criticalStretch;
        this.srsRelaxation = relaxationMs / 1000;
        this.srsReferenceLength = Double.NaN;
    }

    /** The gamma of the short-range stiffness; 0 when there is none, as in the original. */
    public double shortRangeGamma() {
        return srsGamma;
    }

    /**
     * Takes the force that resists the compression of the thick filaments at short lengths, which is in
     * the source of the active force and the original left out (scenario settings "hillCompression",
     * issue #209): the FPE2 of <i>Virtual Muscle</i>,
     * {@code a·c·(e^(k·(l − l₀)) − 1)} over the maximal force, with {@code l} the length over the optimal
     * one and {@code a} the activation, for {@code l < l₀} and never above 0. It pushes against the
     * active force. Cheng, Brown and Loeb (2000, J Neurosci Methods 101:117, Table 1) give, for the slow
     * and the fast fibers of people, c = −0.020, k = −21 and l₀ = 0.70; here the strength and the rate
     * are those numbers without the sign. The factor of activation is that of Brown, Cheng and Loeb
     * (1999, J Muscle Res Cell Motil 20:627), where FPE2 is a part of the contractile element. To be
     * called before the first step; strength 0 takes it off.
     *
     * @param strength over the maximal force (dimensionless)
     * @param rate     per optimal length
     * @param length   the length, over the optimal one, under which the force acts
     */
    public void setCompression(double strength, double rate, double length) {
        this.compressionStrength = strength;
        this.compressionRate = rate;
        this.compressionLength = length;
    }

    /** The strength, the rate and the length of the compression; the strength is 0 when there is none. */
    public double[] compression() {
        return new double[] {compressionStrength, compressionRate, compressionLength};
    }

    /** O comprimento no instante inicial, fixo por músculo. */
    public void setInitialLengthNorm() {
        if (cdMuscle.equals("SOL")) {
            lengthNorm = 0.97026;
        } else if (cdMuscle.equals("MG")) {
            lengthNorm = 1.00972;
        } else if (cdMuscle.equals("LG")) {
            lengthNorm = 1.04775;
        } else if (cdMuscle.equals("TA")) {
            lengthNorm = 1.23948;
        } else {
            lengthNorm = 1;
        }
        length = lengthNorm * optimalLength;
    }

    /**
     * Advances the muscle one step at {@code t} (ms).
     *
     * @throws ModelStoppedException if the fibers are shorter than the sine of the pennation at the
     *                               optimal length, over that length: the angle has no value there, and
     *                               the original went on with NaN (issue #198)
     */
    public void step(double t) {
        calculateActivation(t);

        if (srsGamma > 0 && Double.isNaN(srsReferenceLength)) {
            srsReferenceLength = length;
        }

        double sine = StrictMath.sin(pennationAngleAtOptimalLength);
        // Written so that a length that is NaN stops here too
        if (!(lengthNorm > 0 && sine / lengthNorm <= 1)) {
            throw ModelStoppedException.pennation(cdMuscle, t, lengthNorm, sine);
        }
        pennationAngle = StrictMath.asin(sine / lengthNorm);

        calculateVelocityAndLength(t / 1000);

        lengthNorm = length / optimalLength;
        stretchVelocity = (velocity / optimalLength) / 1000;
        stretchAcceleration = (acceleration / optimalLength) / 1000000;
    }

    private double unitActivation(MotorUnit mu, double t) {
        if (mu == null) {
            return 0;
        }

        AlphaTwitch tw = activationFunction[mu.index() - 1];

        if (!tw.isStarted()) {
            tw.reset(twitchStep, mu.tpeak());
        }

        if (mu.endPlate().size() == 0) {
            return 0;
        }

        int indexSpike = mu.indexSpike();
        int iteration = mu.iteration();

        if (indexSpike < mu.endPlate().size()) {
            double tSpike = mu.endPlate().spike(indexSpike);
            mu.setTSpike(tSpike);

            if (t > tSpike) {
                mu.setIndexSpike(indexSpike + 1);
                tw.start(iteration);
            }
        }

        mu.setIteration(iteration + 1);
        iteration = mu.iteration();

        double f = tw.value(iteration);

        String type = mu.type();
        if ("S".equals(type) || "FR".equals(type) || "FF".equals(type)) {
            double activation = 2 / (1 + StrictMath.exp(-mu.b() * f)) - 1;
            double output = activation * mu.twTet() * mu.gpeak() * mu.reinnervation();

            // The fatigue of the unit (scenario settings "muscleFatigue", issue #105), as in the
            // SOCDS muscle: the activation falls with the capacity left, and the twitch slows
            Fatigue fatigue = mu.fatigue();
            if (fatigue != null) {
                output *= fatigue.capacity();
                fatigue.spend(activation, twitchStep);
                if (fatigue.retime()) {
                    tw.retime(mu.tpeak() * fatigue.timing());
                }
            }
            return output;
        }
        return 0;
    }

    /**
     * The saturated activation of a unit with the twitch of Raikova, times its peak and its
     * twitch–tetanus ratio, as {@code MuscularActivation.f90}. The spikes of the end plate come in
     * the order of time, so the window of 10 half relaxations is kept by two indices that only go
     * forward: the first spike still in it and the first that has not happened yet.
     */
    private double raikovaUnitActivation(MotorUnit mu, double t) {
        if (mu == null) {
            return 0;
        }
        int i = mu.index() - 1;
        MotorUnit.EndPlate plate = mu.endPlate();
        int count = plate.size();
        int next = raikovaNext[i];
        while (next < count && plate.spike(next) <= t) {
            next++;
        }
        raikovaNext[i] = next;
        double window = 10.0 * mu.tHalfRaikova();
        int first = raikovaFirst[i];
        while (first < next && t - plate.spike(first) >= window) {
            first++;
        }
        raikovaFirst[i] = first;

        double sum = 0;
        for (int s = first; s < next; s++) {
            double d = t - plate.spike(s);
            if (d > 0) {
                sum += StrictMath.exp(raikovaLogP[i] + raikovaM[i] * StrictMath.log(d) - raikovaK[i] * d);
            }
        }
        String type = mu.type();
        if ("S".equals(type) || "FR".equals(type) || "FF".equals(type)) {
            double activation = 2 / (1 + StrictMath.exp(-mu.bRaikova() * sum)) - 1;
            double output = activation * mu.twTetRaikova() * mu.gpeakRaikova() * mu.reinnervation();

            // The fatigue of the unit (issue #105): the twitch of Raikova keeps its times, and only the
            // capacity falls
            Fatigue fatigue = mu.fatigue();
            if (fatigue != null) {
                output *= fatigue.capacity();
                fatigue.spend(activation, twitchStep);
            }
            return output;
        }
        return 0;
    }

    private void calculateActivation(double t) {
        double outputI = 0;
        double outputII = 0;
        double maximumForce = 0;

        if (raikovaK != null) {
            for (int n = 0; n < units.length; n++) {
                maximumForce += units[n].gpeakRaikova() * units[n].twTetRaikova();

                if (units[n].type().equals("S")) {
                    outputI += raikovaUnitActivation(picked[n], t);
                } else {
                    outputII += raikovaUnitActivation(picked[n], t);
                }
            }
            normalizeActivation(outputI, outputII, maximumForce);
            return;
        }

        for (int n = 0; n < units.length; n++) {
            maximumForce += units[n].gpeak() * units[n].twTet();

            if (units[n].type().equals("S")) {
                outputI += unitActivation(picked[n], t);
            } else {
                outputII += unitActivation(picked[n], t);
            }
        }

        normalizeActivation(outputI, outputII, maximumForce);
    }

    /**
     * The activation of each type over the maximal force of the units. A muscle with no motor unit, as
     * that of a nucleus with afferents alone, has none and is passive; the original divided zero by
     * zero, and its length, its force and the torque of the ankle were NaN from the first step (issue
     * #198).
     */
    private void normalizeActivation(double slow, double fast, double maximumForce) {
        activationNormSType = maximumForce == 0 ? 0 : slow / maximumForce;
        activationNormFType = maximumForce == 0 ? 0 : fast / maximumForce;
        activationNorm = activationNormSType + activationNormFType;
    }

    private double calculateForceParallelElement(double lengthNorm) {
        forceParallelElement = (StrictMath.exp(skP * (lengthNorm - 1) / EPS0_M)) / (StrictMath.exp(skP));
        return forceParallelElement;
    }

    private double calculateForceViscousElement(double lengthNorm, double stretchVelocity) {
        forceViscousElement = sdP * (stretchVelocity);
        return forceViscousElement;
    }

    private double calculateForceActiveSType(double lengthNorm, double stretchVelocity) {
        double aux1 = activationNormSType;
        double aux2 = forceLengthS(lengthNorm);
        double aux3 = forceVelocity(lengthNorm, stretchVelocity, true);
        forceActiveSType = aux1 * aux2 * aux3;
        return forceActiveSType;
    }

    private double calculateForceActiveFType(double lengthNorm, double stretchVelocity) {
        double aux1 = activationNormFType;
        double aux2 = forceLengthF(lengthNorm);
        double aux3 = forceVelocity(lengthNorm, stretchVelocity, false);
        forceActiveFType = aux1 * aux2 * aux3;
        return forceActiveFType;
    }

    // visible to the package, and not private, so that HillRelationsTest can measure the shape of these
    // relations directly: they are pure functions of published relations, and their shape is a
    // physiological invariant that the suite holds them to.
    static double forceLengthS(double lengthNorm) {
        return StrictMath.exp(-StrictMath.pow(Math.abs((StrictMath.pow(lengthNorm, B_S) - 1) / W_S), P_S));
    }

    static double forceLengthF(double lengthNorm) {
        return StrictMath.exp(-StrictMath.pow(Math.abs((StrictMath.pow(lengthNorm, B_F) - 1) / W_F), P_F));
    }

    /**
     * The force-velocity relation, over the isometric force: one formula for the shortening and another
     * for the lengthening, which meet at 0, where both are 1. The lengthening is {@code stretchVelocity > 0},
     * as in Cheng, Brown and Loeb (2000, Table 1) and in Elias (2013, equation 15). Up to the engine
     * {@code inj1} the switch was at 0.1 L0/s, as in the Fortran ReMoto_AIDP: a slow lengthening had the
     * formula of the shortening, the force jumped by up to 10% at 0.1, and the muscle oscillated there from
     * one step to the next (engine {@code hfv1}, issue #240).
     */
    static double forceVelocity(double lengthNorm, double stretchVelocity, boolean slow) {
        double num;
        double den;

        if (stretchVelocity > 0) {
            if (slow) {
                num = BV_S - (AV0_S + AV1_S * lengthNorm + AV2_S * StrictMath.pow(lengthNorm, 2)) * stretchVelocity;
                den = BV_S + stretchVelocity;
            } else {
                num = BV_F - (AV0_F + AV1_F * lengthNorm + AV2_F * StrictMath.pow(lengthNorm, 2)) * stretchVelocity;
                den = BV_F + stretchVelocity;
            }
        } else {
            if (slow) {
                num = MAXIMUM_VELOCITY_S - stretchVelocity;
                den = MAXIMUM_VELOCITY_S + (stretchVelocity * (CV0_S + CV1_S * lengthNorm));
            } else {
                num = MAXIMUM_VELOCITY_F - stretchVelocity;
                den = MAXIMUM_VELOCITY_F + (stretchVelocity * (CV0_F + CV1_F * lengthNorm));
            }
        }

        return num / den;
    }

    private double calculateContractileElementForce(double lengthNorm, double stretchVelocity) {
        forceNorm = calculateForceParallelElement(lengthNorm)
                + calculateForceViscousElement(lengthNorm, stretchVelocity)
                + calculateForceActiveSType(lengthNorm, stretchVelocity)
                + calculateForceActiveFType(lengthNorm, stretchVelocity);
        if (srsGamma > 0) {
            forceNorm += calculateForceShortRange(lengthNorm);
        }
        if (compressionStrength > 0) {
            forceNorm += calculateForceCompression(lengthNorm);
        }

        return forceNorm * maximumMuscleForce;
    }

    /** The compression of the thick filaments over the maximal force (issue #209): 0 or negative. */
    private double calculateForceCompression(double lengthNorm) {
        forceCompression = lengthNorm < compressionLength
                ? -activationNorm * compressionStrength
                        * (StrictMath.exp(compressionRate * (compressionLength - lengthNorm)) - 1)
                : 0;
        return forceCompression;
    }

    /**
     * The force of the short-range stiffness over the maximal force (issue #144): γ times the active
     * force at this length times the stretch from the reference length, 0 in shortening and constant
     * past the critical stretch (De Groote, Allen and Ting, 2017, Eq. 3).
     */
    private double calculateForceShortRange(double lengthNorm) {
        double stretch = lengthNorm - srsReferenceLength / optimalLength;
        stretch = Math.max(0, Math.min(srsCriticalStretch, stretch));
        double active = activationNormSType * forceLengthS(lengthNorm) + activationNormFType * forceLengthF(lengthNorm);
        forceShortRange = srsGamma * active * stretch;
        return forceShortRange;
    }

    /**
     * Moves the reference length of the short-range stiffness after the length of the step (issue
     * #144): toward the length with the time constant, then no higher than the length and no more
     * than the critical stretch below it.
     */
    private void updateShortRangeReference() {
        srsReferenceLength += (length - srsReferenceLength) * Math.min(1, step / srsRelaxation);
        double limit = srsCriticalStretch * optimalLength;
        if (srsReferenceLength > length) {
            srsReferenceLength = length;
        } else if (length - srsReferenceLength > limit) {
            srsReferenceLength = length - limit;
        }
    }

    /** The acceleration (m/s²) at this length and velocity; package-private for its tests. */
    double calculateAcceleration(double length, double velocity) {
        force = calculateContractileElementForce(length / optimalLength, velocity / optimalLength);

        if (fortranAcceleration) {
            double cos = StrictMath.cos(pennationAngle);
            acceleration = (tendonForce.getAsDouble() - force * cos) / (mass * cos);
        } else {
            acceleration = (tendonForce.getAsDouble() * StrictMath.cos(pennationAngle)
                    - force * StrictMath.pow(StrictMath.cos(pennationAngle), 2)) / mass;
        }

        return acceleration;
    }

    /**
     * Takes the acceleration of the Hill muscle of ReMoto_AIDP ({@code computeAcceleration} in
     * {@code MuscleHill.f90}, issue #118), {@code a = (F_T − F·cos α)/(m·cos α)}, in place of that of
     * the original, {@code a = (F_T·cos α − F·cos² α)/m}, which is cos² α times it. Both vanish
     * where {@code F_T = F·cos α}, so the static equilibrium is the same; the effective inertia is
     * {@code m·cos α} in the Fortran and {@code m/cos α} here. The Fortran gives it in m/ms², with a
     * division by 10⁶, and here it stays in m/s². It runs inside the same semi-implicit step, whose
     * derivative ∂a/∂v by finite difference holds for either. To be called before the first step.
     */
    public void setFortranAcceleration(boolean fortran) {
        this.fortranAcceleration = fortran;
    }

    /** Whether the acceleration is that of ReMoto_AIDP. */
    public boolean fortranAcceleration() {
        return fortranAcceleration;
    }

    /**
     * Advances length and velocity one step, by semi-implicit Euler (engine {@code hill1}).
     *
     * <p>The slope of the force-velocity relation acts as a damper on the mass of the muscle, and a
     * strong damper with explicit Euler is unstable when λ·dt passes 2, with
     * λ = F_max·cos²α/(m·L_opt)·(a·f_L·∂f_V/∂v + sdP). In the soleus, at the default step of 0.05 ms,
     * that happens from ~43% of activation: the muscle starts to oscillate with a period of two steps,
     * the exported force alternates ±20% and the acceleration, ±800 m/s², which the spindle of Mileusnic
     * receives through the term M·L̈ and gives back as Ia bursts of 450 Hz. Up to {@code nrv1} the
     * dynamics was explicit Euler, with the stages of a Runge-Kutta computed and thrown away, and the
     * force and the acceleration stored were those of the last stage, a trial point, and not those of
     * the state.
     *
     * <p>Here the new velocity enters the damping implicitly, linearized:
     * {@code v' = v + dt·a(l, v) / (1 − dt·∂a/∂v)}, with the derivative by finite difference and limited
     * to negative values, which makes the step stable at any activation. The length advances with the new
     * velocity. The force, the acceleration and the parts of the force are those of the state at the end
     * of the step. The force of the tendon is still that of the previous step, as before.
     */
    private void calculateVelocityAndLength(double t) {
        double a0 = calculateAcceleration(length, velocity);
        double dadv = (calculateAcceleration(length, velocity + VELOCITY_DELTA) - a0) / VELOCITY_DELTA;
        double damping = Math.min(dadv, 0);

        velocity = velocity + step * a0 / (1 - step * damping);
        length = length + step * velocity;

        if (srsGamma > 0) {
            updateShortRangeReference();
        }
        calculateAcceleration(length, velocity);

        Rng.newRandom();
    }

    /** Velocity increment of the finite difference of ∂a/∂v (m/s). */
    static final double VELOCITY_DELTA = 1e-6;

    public String cdMuscle() {
        return cdMuscle;
    }

    public MotorUnit[] units() {
        return units;
    }

    public double maximumMuscleForce() {
        return maximumMuscleForce;
    }

    public double optimalLength() {
        return optimalLength;
    }

    public double slackTendonLength() {
        return slackTendonLength;
    }

    public double mass() {
        return mass;
    }

    public double force() {
        return force;
    }

    public double forceNorm() {
        return forceNorm;
    }

    public double length() {
        return length;
    }

    public double lengthNorm() {
        return lengthNorm;
    }

    public double velocity() {
        return velocity;
    }

    public double acceleration() {
        return acceleration;
    }

    public double stretchVelocity() {
        return stretchVelocity;
    }

    public double stretchAcceleration() {
        return stretchAcceleration;
    }

    public double pennationAngle() {
        return pennationAngle;
    }

    public double forceParallelElement() {
        return forceParallelElement;
    }

    public double forceViscousElement() {
        return forceViscousElement;
    }

    public double forceActiveSType() {
        return forceActiveSType;
    }

    public double forceActiveFType() {
        return forceActiveFType;
    }

    /** The force of the short-range stiffness over the maximal force; 0 without it (issue #144). */
    public double forceShortRange() {
        return forceShortRange;
    }

    /** The compression of the thick filaments over the maximal force, 0 or negative (issue #209). */
    public double forceCompression() {
        return forceCompression;
    }

    /**
     * The reference length of the short-range stiffness (m), from which its stretch is counted; NaN
     * without it, or before the first step (issue #144).
     */
    public double shortRangeReferenceLength() {
        return srsReferenceLength;
    }

    /** The critical stretch of the short-range stiffness, over the optimal length (issue #144). */
    public double shortRangeCriticalStretch() {
        return srsCriticalStretch;
    }

    /** The time constant with which the reference length follows the fiber (ms) (issue #144). */
    public double shortRangeRelaxationMs() {
        return srsRelaxation * 1000;
    }

    public double activationNorm() {
        return activationNorm;
    }

    public double activationNormSType() {
        return activationNormSType;
    }

    public double activationNormFType() {
        return activationNormFType;
    }
}
