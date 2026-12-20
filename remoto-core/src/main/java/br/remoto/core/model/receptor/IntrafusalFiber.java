package br.remoto.core.model.receptor;

/**
 * Fibra intrafusal do fuso de Mileusnic et al. (2006): constantes do modelo e o estado comum
 * (comprimento normalizado, velocidade e aceleração de estiramento, ativação fusimotora e tensão).
 */
abstract class IntrafusalFiber {

    static final double K_SR = 10.4649;
    static final double K_PR = 0.1500;
    static final double M = 0.0002;
    static final double beta_1 = 0.2592;
    static final double beta_2_chain = -0.0690;
    static final double GAMMA_1 = 0.0289;
    static final double GAMMA_2_chain = 0.0954;
    static final double C_lengthening = 1;
    static final double C_shortening = 0.4200;
    static final double X_chain = 0.7;
    static final double L_SR_N = 0.0423;
    static final double a = 0.3;
    static final double R = 0.46;
    static final double L_SR_0 = 0.04;
    static final double L_PR_0 = 0.76;
    static final double L_secondary_chain = 0.04;
    static final double freq_chain = 90;
    static final double p = 2;

    protected final String cdMuscle;

    protected double gamma_static;
    protected double gamma_dynamic;
    protected double time_step;
    protected double fusimotorActivation;
    protected double intrafusalFiberTension;
    protected double beta;
    protected double GAMMA;

    /**
     * Whether the fiber has no mass (scenario settings "spindleMass", issue #154). The source adds
     * {@link #M} after fitting the model, for numerical stability, and reports no effect of it on its
     * ramps; on the faster stretches of a reflex it has one.
     */
    protected boolean massless;

    protected double lengthNorm;
    protected double stretchVelocity;
    protected double stretchAcceleration;

    /** @param step passo da simulação (ms) */
    protected IntrafusalFiber(String cdMuscle, double step, double gamma_dyn, double gamma_static) {
        this.cdMuscle = cdMuscle;
        this.time_step = step / 1000;
        this.gamma_dynamic = gamma_dyn;
        this.gamma_static = gamma_static;
    }

    /** Muda os disparos fusimotores (Hz) a partir do próximo passo. */
    void setFusimotor(double gammaDynamic, double gammaStatic) {
        this.gamma_dynamic = gammaDynamic;
        this.gamma_static = gammaStatic;
    }

    public abstract double calculateFusimotorActivation(double t);

    public abstract double calculatePrimaryAfferentActivity(double t);

    public abstract double calculateSecondaryAfferentActivity(double t);

    public abstract double calculateFiberTension(double t);

    protected abstract void betaAndGammaFuncs(double t);

    void setMassless(boolean massless) {
        this.massless = massless;
    }

    /**
     * The tension of a fiber without mass after one step: equation 3 of Mileusnic et al. (2006) with
     * {@code M = 0}, where the damping of the polar region balances the rest of the tension,
     * <pre>T = C·beta·sign(v)·|v|^a·|L_PR - R| + K_PR·(L_PR - L_PR_0) + GAMMA,  v = dL/dt - (dT/dt)/K_SR,</pre>
     * solved for {@code v}, which leaves one equation of first order for the tension. The step is an
     * implicit Euler one, with {@code |L_PR - R|} of the step before: explicit, it is unstable at fast
     * stretches.
     */
    protected double masslessTension() {
        double polar = Math.abs(lengthNorm - L_SR_0 - intrafusalFiberTension / K_SR - R);
        double stiffness = 1 + K_PR / K_SR;
        double passive = K_PR * (lengthNorm - L_SR_0 - L_PR_0) + GAMMA;
        // the tension that the damping carries if the polar region keeps its length during the step
        double rigid = stiffness * (intrafusalFiberTension + time_step * K_SR * stretchVelocity) - passive;
        if (rigid == 0) {
            return passive / stiffness;
        }
        double scale = (rigid > 0 ? C_lengthening : C_shortening) * beta * polar;
        double slip = stiffness * time_step * K_SR;
        // x + slip·(x/scale)^(1/a) = |rigid| has one root in (0, |rigid|], and Newton goes down to it
        double x = Math.abs(rigid);
        for (int i = 0; i < 100; i++) {
            double velocity = StrictMath.pow(x / scale, 1 / a);
            double change = (x + slip * velocity - Math.abs(rigid)) / (1 + slip * velocity / (a * x));
            x -= change;
            if (change <= 1e-13 * x) {
                break;
            }
        }
        return (Math.signum(rigid) * x + passive) / stiffness;
    }

    public double calculateC(double stretch_velocity, double dT) {
        if ((stretch_velocity - dT / K_SR) >= 0) return C_lengthening;
        else return C_shortening;
    }

    void setLengthNorm(double lengthNorm) {
        this.lengthNorm = lengthNorm;
    }

    void setStretchVelocity(double stretchVelocity) {
        this.stretchVelocity = stretchVelocity;
    }

    void setStretchAcceleration(double stretchAcceleration) {
        this.stretchAcceleration = stretchAcceleration;
    }

    double fusimotorActivation() {
        return fusimotorActivation;
    }

    double intrafusalFiberTension() {
        return intrafusalFiberTension;
    }
}
