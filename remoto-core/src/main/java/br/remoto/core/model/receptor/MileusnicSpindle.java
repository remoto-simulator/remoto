package br.remoto.core.model.receptor;

import br.remoto.core.model.random.Rng;

import java.util.Random;

/**
 * The muscle spindle of Mileusnic et al. (2006): three intrafusal fibers (bag1, bag2 and chain)
 * driven by the length of the fascicle and by the dynamic and static fusimotor firing. The primary
 * afferent (Ia) combines the three with partial occlusion: the larger of the parts of bag1 and of
 * bag2 + chain, plus {@value #S} times the smaller; the secondary (II) adds bag2 and chain. In the
 * original ReMoto the part of the chain is always zero ({@link Chain}).
 *
 * <p>As in the original ReMoto, at each value of the Ia the spindle makes a generator out of
 * {@link Rng} for a disturbance of zero standard deviation (the draw changes the sequence of random
 * numbers of the rest of the simulation).
 */
public final class MileusnicSpindle {

    /** The intrafusal fibers of the spindle. */
    public enum Mass {
        /** With the mass of the source, 0.0002 force units over L0/s². */
        ORIGINAL("original"),
        /** Without it: the model that the source fitted to the afferents, before adding the mass. */
        NONE("none");

        private final String code;

        Mass(String code) {
            this.code = code;
        }

        /** The value of this choice in the settings of a scenario. */
        public String code() {
            return code;
        }

        /** The choice of a value of the settings; null when there is none with that value. */
        public static Mass of(String code) {
            for (Mass choice : values()) {
                if (choice.code.equals(code)) {
                    return choice;
                }
            }
            return null;
        }
    }

    /** What the chain fiber gives to the afferents. */
    public enum Chain {
        /** Nothing, as in the original program, which never sets its gains. */
        ORIGINAL("original"),
        /** What it gives in the source: a part of its own in the Ia and in the II, with the gains of bag2. */
        SOURCE("source");

        private final String code;

        Chain(String code) {
            this.code = code;
        }

        /** The value of this choice in the settings of a scenario. */
        public String code() {
            return code;
        }

        /** The choice of a value of the settings; null when there is none with that value. */
        public static Chain of(String code) {
            for (Chain choice : values()) {
                if (choice.code.equals(code)) {
                    return choice;
                }
            }
            return null;
        }
    }

    /** Weight of the smaller part in the partial occlusion of the Ia. */
    static final double S = 0.156;

    private final Bag1Fiber bag1;
    private final Bag2Fiber bag2;
    private final ChainFiber chain;

    private double iaFiringRate;
    private double iiFiringRate;

    /**
     * @param step time step of the simulation (ms)
     * @param gammaDynamic dynamic fusimotor firing (Hz)
     * @param gammaStatic static fusimotor firing (Hz)
     * @param primaryBag2AndChainGain gain of the Ia for the bag2 fiber, and for the chain fiber when
     *        {@link #setChain} gives it one
     * @param secondaryBag2AndChainGain the same for the II
     */
    public MileusnicSpindle(String cdMuscle, double step, double gammaDynamic, double gammaStatic,
            double primaryBag1Gain, double primaryBag2AndChainGain, double secondaryBag2AndChainGain) {
        bag1 = new Bag1Fiber(cdMuscle, step, gammaDynamic, gammaStatic, primaryBag1Gain);
        bag2 = new Bag2Fiber(cdMuscle, step, gammaDynamic, gammaStatic, primaryBag2AndChainGain,
                secondaryBag2AndChainGain);
        chain = new ChainFiber(cdMuscle, step, gammaDynamic, gammaStatic);
    }

    /** Chooses the mass of the intrafusal fibers, before the first step. Without it, the source's. */
    public void setMass(Mass mass) {
        boolean massless = mass == Mass.NONE;
        bag1.setMassless(massless);
        bag2.setMassless(massless);
        chain.setMassless(massless);
    }

    /** Chooses what the chain fiber gives to the afferents, before the first step. Without it, nothing. */
    public void setChain(Chain choice) {
        boolean source = choice == Chain.SOURCE;
        chain.setGains(source ? bag2.primaryGain() : 0, source ? bag2.secondaryGain() : 0);
    }

    /**
     * Changes the dynamic and static fusimotor firing (Hz) from the next step on: the drive is no
     * longer constant when the scenario modulates it over time.
     */
    public void setFusimotor(double gammaDynamic, double gammaStatic) {
        bag1.setFusimotor(gammaDynamic, gammaStatic);
        bag2.setFusimotor(gammaDynamic, gammaStatic);
        chain.setFusimotor(gammaDynamic, gammaStatic);
    }

    /**
     * Takes the spindle one step ahead.
     *
     * @param t time (ms)
     * @param fascicleLength normalized length of the fascicle
     * @param velocity velocity of the stretch (per ms)
     * @param acceleration acceleration of the stretch (per ms²)
     */
    public void step(double t, double fascicleLength, double velocity, double acceleration) {
        bag1.setLengthNorm(fascicleLength);
        bag2.setLengthNorm(fascicleLength);
        chain.setLengthNorm(fascicleLength);

        bag1.setStretchVelocity(velocity * 1000);
        bag2.setStretchVelocity(velocity * 1000);
        chain.setStretchVelocity(velocity * 1000);

        bag1.setStretchAcceleration(acceleration * 1000000);
        bag2.setStretchAcceleration(acceleration * 1000000);
        chain.setStretchAcceleration(acceleration * 1000000);

        double ts = t / 1000;

        bag1.calculateFusimotorActivation(ts);
        bag2.calculateFusimotorActivation(ts);
        chain.calculateFusimotorActivation(ts);

        bag1.calculateFiberTension(ts);
        bag2.calculateFiberTension(ts);
        chain.calculateFiberTension(ts);

        iaFiringRate = calculateIa(ts);
        iiFiringRate = calculateII(ts);
    }

    private double calculateIa(double t) {
        double primaryBag1 = bag1.calculatePrimaryAfferentActivity(t);
        double primaryBag2 = bag2.calculatePrimaryAfferentActivity(t);
        double primaryChain = chain.calculatePrimaryAfferentActivity(t);

        // disturbance of the rate, to test stochastic resonance, turned off (deviation 0)
        Random fRandom = Rng.newRandom();
        double stdDev = 0.0;
        double disturbanceFrequency = stdDev * fRandom.nextGaussian();
        if (disturbanceFrequency < 0) {
            disturbanceFrequency = 0;
        }

        double smaller;
        double larger;

        if (primaryBag1 >= (primaryBag2 + primaryChain)) {
            larger = primaryBag1;
            smaller = (primaryBag2 + primaryChain);
        } else {
            larger = (primaryBag2 + primaryChain);
            smaller = primaryBag1;
        }

        return S * smaller + larger + disturbanceFrequency;
    }

    private double calculateII(double t) {
        double secondaryBag2 = bag2.calculateSecondaryAfferentActivity(t);
        double secondaryChain = chain.calculateSecondaryAfferentActivity(t);

        return secondaryBag2 + secondaryChain;
    }

    /** Rate of the primary afferent (Hz) at the last step. */
    public double iaFiringRate() {
        return iaFiringRate;
    }

    /** Rate of the secondary afferent (Hz) at the last step. */
    public double iiFiringRate() {
        return iiFiringRate;
    }

    /** Fusimotor activation of the bag1, bag2 and chain fibers. */
    public double[] fusimotorActivations() {
        return new double[] {bag1.fusimotorActivation(), bag2.fusimotorActivation(), chain.fusimotorActivation()};
    }

    /** Tension of the bag1, bag2 and chain fibers. */
    public double[] fiberTensions() {
        return new double[] {bag1.intrafusalFiberTension(), bag2.intrafusalFiberTension(), chain.intrafusalFiberTension()};
    }
}
