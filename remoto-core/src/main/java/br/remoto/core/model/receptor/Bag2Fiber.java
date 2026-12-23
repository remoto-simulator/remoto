package br.remoto.core.model.receptor;

/**
 * Bag2 fiber (static fusimotor drive) of the spindle of Mileusnic et al. (2006).
 *
 * <p>The body is that of the original ReMoto, with no change in the expressions: Euler integration
 * of the tension and of the fusimotor activation (the original has the Runge-Kutta commented out),
 * with the step in seconds.
 */
@SuppressWarnings("unused")
final class Bag2Fiber extends IntrafusalFiber {

    public static final double beta_0_bag2_chain = 0.0822;
    public static final double beta_2_bag2 = -0.0460;
    public static final double GAMMA_2_bag2 = 0.0636;
    public static final double X_bag2 = 0.7;
    public static final double L_PR_N_bag2_and_chain = 0.89;

    private double G_primary_bag2_and_chain;
    private double G_secondary_bag2_and_chain;
    public static final double L_secondary_bag2 = 0.04;
    public static final double tau_bag2 = 0.205;
    public static final double freq_bag2 = 60;

    private double z = 0;

    private double k1_T = 0;
    private double k2_T = 0;
    private double k3_T = 0;
    private double k4_T = 0;

    private double k1_z = 0;
    private double k2_z = 0;
    private double k3_z = 0;
    private double k4_z = 0;

    Bag2Fiber(String cdMuscle, double step, double gamma_dyn, double gamma_static,
            double primaryBag2AndChainGain, double secondaryBag2AndChainGain) {
        super(cdMuscle, step, gamma_dyn, gamma_static);
        this.time_step = step / 1000;
        if (cdMuscle.equals("SOL") || cdMuscle.equals("MG") || cdMuscle.equals("LG") || cdMuscle.equals("TA")) {
            this.G_primary_bag2_and_chain = primaryBag2AndChainGain;
            this.G_secondary_bag2_and_chain = secondaryBag2AndChainGain;
        } else
            this.G_primary_bag2_and_chain = 0;
    }

    /** The gain of the primary afferent (spikes/s over L0): 0 out of the ankle muscles. */
    double primaryGain() {
        return G_primary_bag2_and_chain;
    }

    /** The gain of the secondary afferent (spikes/s over L0): 0 out of the ankle muscles. */
    double secondaryGain() {
        return G_secondary_bag2_and_chain;
    }


    protected void betaAndGammaFuncs(double t){

        double f_static = fusimotorActivation;
        beta = beta_0_bag2_chain + beta_2_bag2 * f_static;
        GAMMA = GAMMA_2_bag2 * f_static;
    }

    @Override
    public double calculateFusimotorActivation(double t){

        if (t == 0){
            fusimotorActivation = 0;
        }
        else{
            try
            {

                double k1_bag2 = Df_static_bag2Dt(t                    , fusimotorActivation);

                fusimotorActivation =  fusimotorActivation + (time_step * (k1_bag2));

            }
            catch (RuntimeException e)
            {
                throw new IllegalStateException("Fusimotor Activation: " + e.getMessage(), e);
            }
        }
        return fusimotorActivation;
    }

    private double Df_static_bag2Dt(double t, double f_static){

        double term1 = StrictMath.pow(gamma_static, p)/tau_bag2;

        double term2 = StrictMath.pow(gamma_static, p) + StrictMath.pow(freq_bag2, p);

        double term3 = f_static/tau_bag2;

        return (term1/term2) - term3;
    }

    @Override
public double calculateFiberTension(double t) {

        if (t == 0){
            intrafusalFiberTension = 0;
        }
        else if (massless) {
            betaAndGammaFuncs(t);
            intrafusalFiberTension = masslessTension();
        }
        else{
            try
            {

                k1_T = f1(t                    , intrafusalFiberTension                     , z);

                intrafusalFiberTension =  intrafusalFiberTension + (time_step * (k1_T));

                k1_z = f2(t                    , intrafusalFiberTension                     , z);

                z = z + (time_step * (k1_z));

            }
            catch (RuntimeException e)
            {
                throw new IllegalStateException("Fusimotor Activation: " + e.getMessage(), e);
            }
        }
        return intrafusalFiberTension;
    }

    private double f1(double t, double T, double z) {

        return z;
    }

    private double f2(double t, double T, double z) {

        betaAndGammaFuncs(t);

        double term1 = K_SR/M;

        double term2 = calculateC(stretchVelocity, z) * beta * Math.signum(stretchVelocity - z/K_SR) *
                        StrictMath.pow(Math.abs(stretchVelocity - z/K_SR), a) * Math.abs(lengthNorm - L_SR_0 - T/K_SR - R);

        double term3 = K_PR * (lengthNorm - L_SR_0 - T/K_SR - L_PR_0);

        double term4 = M * stretchAcceleration;

        double term5 = GAMMA;

        double term6 = T;

        return term1 * (term2 + term3 + term4 + term5 - term6);
    }

    @Override
    public double calculatePrimaryAfferentActivity(double t) {
        double afferentActivity;
        afferentActivity = G_primary_bag2_and_chain * ((intrafusalFiberTension/K_SR) - (L_SR_N - L_SR_0));
        if (afferentActivity < 0) afferentActivity = 0;
        return afferentActivity;
    }

    public double calculateSecondaryAfferentActivity(double t) {
        double term1;
        double term2;
        double afferentActivity;

        term1 = X_bag2 * (L_secondary_bag2/L_SR_0) * ((intrafusalFiberTension/K_SR) - (L_SR_N - L_SR_0));

        term2 = (1 - X_bag2) * (L_secondary_bag2/L_PR_0) * (lengthNorm - (intrafusalFiberTension/K_SR) - L_SR_0 - L_PR_N_bag2_and_chain);

        afferentActivity = G_secondary_bag2_and_chain * (term1 + term2);
        if (afferentActivity < 0) afferentActivity = 0;
        return afferentActivity;
    }
}
