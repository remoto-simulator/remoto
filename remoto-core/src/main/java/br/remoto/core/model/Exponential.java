package br.remoto.core.model;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * The exponential of the pulse channels and of the synapses (engine {@code exp1}, issue #253): additions,
 * multiplications and a table, in plain Java. Since Java 17 plain arithmetic gives the same bits on every machine,
 * so this function does too, as {@link StrictMath#exp} does and {@link Math#exp} does not, in less time than
 * {@code StrictMath} takes.
 *
 * <p>The method is that of Tang (1989, ACM Trans. Math. Softw. 15, 144-157): with x = (128 e + j) ln 2 / 128 + r,
 * exp(x) is 2<sup>e</sup> times 2<sup>j/128</sup>, from the table, times exp(r), from a polynomial of degree 5. As r is
 * at most ln 2 / 256, the first term that the polynomial leaves out is below 10<sup>-18</sup>.
 *
 * <p>The largest error found is 0.51 ulp of the exact value, and at most 1 ulp from {@code StrictMath.exp}
 * ({@code ExponentialTest}). exp(0) is exactly 1, and a negative number never gives more than 1.
 */
public final class Exponential {

    /** Between these two the result is a normal number; outside, {@link StrictMath#exp} deals with it, and with NaN. */
    private static final double LOWEST = -700;
    private static final double HIGHEST = 700;

    private static final int PARTS = 128;
    private static final double PARTS_PER_UNIT = 0x1.71547652b82fep7;     // 128 / ln 2
    /** ln 2 / 128 in two numbers. The first has 36 bits, so that its product by any whole number used here is exact. */
    private static final double PART_HIGH = 0x1.62e42fefa0000p-8;
    private static final double PART_LOW = 0x1.cf79abc9e3b3ap-47;
    /** Added to a number, leaves the nearest whole one in the lowest bits. */
    private static final double ROUND = 0x1.8p52;

    private static final double C3 = 1.0 / 6;
    private static final double C4 = 1.0 / 24;
    private static final double C5 = 1.0 / 120;

    /** For each j, 2^(j/128) as a double and, next to it, what that double lacks, relative to it. */
    private static final double[] POWERS = powers();

    private Exponential() {
    }

    /** e raised to {@code x}. */
    public static double exp(double x) {
        if (!(x > LOWEST && x < HIGHEST)) {
            return StrictMath.exp(x);
        }
        double rounded = x * PARTS_PER_UNIT + ROUND;
        long bits = Double.doubleToRawLongBits(rounded);      // 128 e + j, in the lowest bits
        double parts = rounded - ROUND;
        double r = (x - parts * PART_HIGH) - parts * PART_LOW;
        double r2 = r * r;
        int j = 2 * (int) (bits & (PARTS - 1));
        double more = POWERS[j + 1] + r + r2 * (0.5 + r * C3 + r2 * (C4 + r * C5));
        // e goes straight to the exponent of the double
        double power = Double.longBitsToDouble(Double.doubleToRawLongBits(POWERS[j]) + (bits >> 7 << 52));
        return power + power * more;
    }

    /** Whole numbers and square roots of {@link BigDecimal}: the same on every machine, whose bits the test holds. */
    private static double[] powers() {
        MathContext digits = new MathContext(50);
        BigDecimal root = BigDecimal.TWO;
        for (int parts = 1; parts < PARTS; parts *= 2) {
            root = root.sqrt(digits);
        }
        double[] powers = new double[2 * PARTS];
        BigDecimal exact = BigDecimal.ONE;
        for (int j = 0; j < PARTS; j++) {
            BigDecimal near = new BigDecimal(exact.doubleValue());
            powers[2 * j] = near.doubleValue();
            powers[2 * j + 1] = exact.subtract(near).divide(near, digits).doubleValue();
            exact = exact.multiply(root, digits);
        }
        return powers;
    }
}
