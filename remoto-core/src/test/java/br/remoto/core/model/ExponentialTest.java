package br.remoto.core.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The exponential of the core (issue #253): how far it is from the exact value and from {@link StrictMath}, and its
 * very bits, which every machine has to give. The CI runs this class on Linux, Windows and macOS arm64.
 */
class ExponentialTest {

    private static final MathContext DIGITS = new MathContext(45);

    @Test
    void theErrorIsBarelyAboveThatOfTheNearestDouble() {
        Random random = new Random(1);
        double largest = 0;
        for (int i = 0; i < 12_000; i++) {
            double x = switch (i % 3) {
                case 0 -> -699.9 * random.nextDouble();
                case 1 -> -5 * random.nextDouble();         // where most of the arguments of the engine are
                default -> 1399.8 * random.nextDouble() - 699.9;
            };
            double value = Exponential.exp(x);
            double error = exact(x).subtract(new BigDecimal(value)).abs()
                    .divide(new BigDecimal(Math.ulp(value)), DIGITS).doubleValue();
            largest = Math.max(largest, error);
        }
        assertThat(largest).as("largest error, in ulp of the exact value").isBetween(0.5, 0.52);
    }

    @Test
    void itIsAtMostOneUlpFromStrictMath() {
        Random random = new Random(2);
        for (int i = 0; i < 1_000_000; i++) {
            double x = (i % 2 == 0 ? -700 : -7) * random.nextDouble();
            double strict = StrictMath.exp(x);
            assertThat(Math.abs(Exponential.exp(x) - strict) <= Math.ulp(strict)).as("exp(%s)", x).isTrue();
        }
    }

    @Test
    void outsideTheRangeOfTheTableItIsStrictMath() {
        for (double x : new double[] {-700, 700, -708.5, -744, -745.2, -1e6, 709.7, 710, 1e6,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN}) {
            assertThat(Exponential.exp(x)).as("exp(%s)", x).isEqualTo(Double.valueOf(StrictMath.exp(x)));
        }
    }

    /** A gate or a sum that decays never grows: exp(0) is exactly 1, and nothing below 0 gives more than 1. */
    @Test
    void aNegativeArgumentNeverGivesMoreThanOne() {
        assertThat(Exponential.exp(0.0)).isEqualTo(1.0);
        assertThat(Exponential.exp(-0.0)).isEqualTo(1.0);
        for (double x = -1; x < -1e-320; x *= 0.99) {
            assertThat(Exponential.exp(x) <= 1.0).as("exp(%s)", x).isTrue();
        }
    }

    /**
     * The bits of 200 000 results, over the whole table and the whole range. If they differ on one machine only, that
     * machine breaks the contract of section 2 of CONSTITUTION.md. If they differ on all of them, the function changed,
     * and with it every result of the engine: that takes a new engine version and new references.
     */
    @Test
    void theBitsAreTheSameOnEveryMachine() throws Exception {
        assertThat(Exponential.exp(-1)).isEqualTo(0x1.78b56362cef38p-2);
        assertThat(Exponential.exp(-0.001)).isEqualTo(0x1.ff7cfe56f1a9ep-1);
        assertThat(Exponential.exp(-123.456)).isEqualTo(0x1.da9fb9e4ee72p-179);

        Random random = new Random(3);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        ByteBuffer number = ByteBuffer.allocate(Double.BYTES);
        for (int i = 0; i < 200_000; i++) {
            double x = i % 2 == 0 ? -5 * random.nextDouble() : 1400 * random.nextDouble() - 700;
            digest.update(number.putDouble(0, Exponential.exp(x)).array());
        }
        assertThat(HexFormat.of().formatHex(digest.digest()))
                .isEqualTo("539354c7b58d799e05c82c20518c4149fbe19696355a33649834d490673fc58c");
    }

    /** The exact value to 40 digits: the series of the argument over 2^16, squared 16 times. */
    private static BigDecimal exact(double x) {
        BigDecimal part = new BigDecimal(x).divide(BigDecimal.valueOf(1 << 16));
        BigDecimal term = BigDecimal.ONE;
        BigDecimal sum = BigDecimal.ONE;
        for (int i = 1; i < 16; i++) {
            term = term.multiply(part, DIGITS).divide(BigDecimal.valueOf(i), DIGITS);
            sum = sum.add(term, DIGITS);
        }
        for (int i = 0; i < 16; i++) {
            sum = sum.multiply(sum, DIGITS);
        }
        return sum;
    }
}
