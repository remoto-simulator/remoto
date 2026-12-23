package br.remoto.core.model.receptor;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The chain fiber of the spindle (issue #197): in the original program it is integrated at every
 * step and gives nothing to the afferents, because its gains are never set, and with
 * {@link MileusnicSpindle.Chain#SOURCE} it gives to the Ia and to the II what Mileusnic et al.
 * (2006) say, with the gains of the bag2.
 *
 * <p>The published scenarios run with the first. If a gain reaches the chain without the choice, the
 * references of the scenarios with a spindle change, and a test here fails. The size of the effect
 * against the figures of the source is in {@link SpindleShorteningPauseTest}.
 */
class ChainFiberTest {

    private static final double STEP = 0.05;

    /** The gains of a scenario that sets none, from {@code ConfigurationAssembler}. */
    private static final double BAG1 = 7000;
    private static final double PRIMARY = 3800;
    private static final double SECONDARY = 3000;

    /** A ramp from 0.90 to 1.10 L0 at 0.2 L0/s and back: the length at a time (ms). */
    private static final double V = 0.2 / 1000;
    private static final double TURN = 1000;

    private static double velocity(double t) {
        return t < TURN ? V : -V;
    }

    private static double length(double t) {
        return t < TURN ? 0.90 + V * t : 1.10 - V * (t - TURN);
    }

    /** One step of a fiber alone, in the units and in the order of the spindle. */
    private static void step(IntrafusalFiber fiber, double t) {
        fiber.setLengthNorm(length(t));
        fiber.setStretchVelocity(velocity(t) * 1000);
        fiber.setStretchAcceleration(0);
        fiber.calculateFusimotorActivation(t / 1000);
        fiber.calculateFiberTension(t / 1000);
    }

    @Test
    void withoutGainsTheChainIsIntegratedAndGivesNothing() {
        ChainFiber chain = new ChainFiber("SOL", STEP, 70, 70);
        double tension = 0;
        for (int i = 0; i < 40_000; i++) {
            double t = i * STEP;
            step(chain, t);
            tension = Math.max(tension, Math.abs(chain.intrafusalFiberTension()));
            assertThat(chain.calculatePrimaryAfferentActivity(t / 1000)).isZero();
            assertThat(chain.calculateSecondaryAfferentActivity(t / 1000)).isZero();
        }
        assertThat(tension).as("the tension moves: the fiber is integrated").isGreaterThan(0);
    }

    @Test
    void byDefaultTheSpindleIsThatOfTheTwoBagsBitForBit() {
        MileusnicSpindle untouched = new MileusnicSpindle("SOL", STEP, 70, 70, BAG1, PRIMARY, SECONDARY);
        MileusnicSpindle original = new MileusnicSpindle("SOL", STEP, 70, 70, BAG1, PRIMARY, SECONDARY);
        original.setChain(MileusnicSpindle.Chain.ORIGINAL);
        Bag1Fiber bag1 = new Bag1Fiber("SOL", STEP, 70, 70, BAG1);
        Bag2Fiber bag2 = new Bag2Fiber("SOL", STEP, 70, 70, PRIMARY, SECONDARY);
        double highest = 0;
        for (int i = 0; i < 40_000; i++) {
            double t = i * STEP;
            step(bag1, t);
            step(bag2, t);
            untouched.step(t, length(t), velocity(t), 0);
            original.step(t, length(t), velocity(t), 0);
            double ia = occlusion(bag1.calculatePrimaryAfferentActivity(t), bag2.calculatePrimaryAfferentActivity(t));
            double ii = bag2.calculateSecondaryAfferentActivity(t);
            assertThat(untouched.iaFiringRate()).isEqualTo(ia);
            assertThat(untouched.iiFiringRate()).isEqualTo(ii);
            assertThat(original.iaFiringRate()).isEqualTo(ia);
            assertThat(original.iiFiringRate()).isEqualTo(ii);
            highest = Math.max(highest, ia);
        }
        assertThat(highest).as("the spindle answers the ramp").isGreaterThan(20);
    }

    @Test
    void withTheChoiceOfTheSourceTheChainAddsToTheBag2InTheIaAndInTheIi() {
        MileusnicSpindle spindle = new MileusnicSpindle("SOL", STEP, 70, 70, BAG1, PRIMARY, SECONDARY);
        spindle.setChain(MileusnicSpindle.Chain.SOURCE);
        Bag1Fiber bag1 = new Bag1Fiber("SOL", STEP, 70, 70, BAG1);
        Bag2Fiber bag2 = new Bag2Fiber("SOL", STEP, 70, 70, PRIMARY, SECONDARY);
        ChainFiber chain = new ChainFiber("SOL", STEP, 70, 70);
        chain.setGains(PRIMARY, SECONDARY);
        double fromTheChain = 0;
        for (int i = 0; i < 40_000; i++) {
            double t = i * STEP;
            step(bag1, t);
            step(bag2, t);
            step(chain, t);
            spindle.step(t, length(t), velocity(t), 0);
            assertThat(spindle.iaFiringRate()).isEqualTo(occlusion(bag1.calculatePrimaryAfferentActivity(t),
                    bag2.calculatePrimaryAfferentActivity(t) + chain.calculatePrimaryAfferentActivity(t)));
            assertThat(spindle.iiFiringRate()).isEqualTo(
                    bag2.calculateSecondaryAfferentActivity(t) + chain.calculateSecondaryAfferentActivity(t));
            fromTheChain = Math.max(fromTheChain, chain.calculatePrimaryAfferentActivity(t));
        }
        assertThat(fromTheChain).as("the chain gives something").isGreaterThan(10);
    }

    /** The original gives gains only to the spindles of the ankle; the chain follows the bag2. */
    @Test
    void outOfTheAnkleTheChainStaysSilentWithTheChoice() {
        MileusnicSpindle spindle = new MileusnicSpindle("VL", STEP, 70, 70, BAG1, PRIMARY, SECONDARY);
        spindle.setChain(MileusnicSpindle.Chain.SOURCE);
        for (int i = 0; i < 20_000; i++) {
            double t = i * STEP;
            spindle.step(t, length(t), velocity(t), 0);
            assertThat(spindle.iaFiringRate()).isZero();
            assertThat(spindle.iiFiringRate()).isZero();
        }
    }

    private static double occlusion(double bag1, double bag2AndChain) {
        return MileusnicSpindle.S * Math.min(bag1, bag2AndChain) + Math.max(bag1, bag2AndChain);
    }
}
