package br.remoto.core.model.random;

/** Sorteios das distribuições usadas pelos modelos, sobre {@link Rng}. */
public final class Draws {

    private Draws() {
    }

    /**
     * Aproximação de uma gaussiana pela soma de 12 uniformes (Irwin-Hall), como no ReMoto
     * original: média {@code m}, desvio-padrão {@code dp}.
     */
    public static double gaussian(double m, double dp) {
        double aux = 0.0;
        for (int i = 1; i <= 12; i++) {
            aux += Rng.random();
        }
        return m + dp * (aux - 6.0);
    }

    /**
     * A gamma draw of order (shape) {@code k} and scale {@code a}: mean {@code a·k}, coefficient of
     * variation {@code 1/√k}.
     *
     * <p><b>The whole part of the order</b> is the product of {@code ⌊k⌋} uniform draws, as in the
     * original, so a whole order draws the same numbers in the same sequence as it always did. With
     * {@code k} = 0 the product stays 1 and the result is {@code -a·log(1)}; with an infinite
     * {@code a}, that is NaN, as in the original.
     *
     * <p><b>The fractional part</b> {@code δ = k − ⌊k⌋}, when there is one, adds a gamma draw of
     * order δ, drawn after the whole part: a gamma of order {@code k} is the sum of independent
     * gammas of orders {@code ⌊k⌋} and δ. Until engine {@code gam1} the loop ran {@code ⌊k⌋} times
     * and that was all, so an order of 2.5 gave the draws of order 2 with the scale of 2.5: a mean
     * of {@code a·⌊k⌋} instead of {@code a·k}, and for an order below 1 always exactly 0.
     *
     * <p>The gamma of order δ below 1 is {@code B·E}, with {@code E} exponential and {@code B} a
     * beta(δ, 1 − δ) variate drawn by the rejection of Jöhnk (1964): {@code X = U^(1/δ)} and
     * {@code Y = V^(1/(1−δ))} are accepted when {@code X + Y ≤ 1}, and {@code B = X/(X + Y)}. At
     * least π/4 of the pairs are accepted, whatever δ. It needs uniform draws, a power and a
     * logarithm, all through {@code StrictMath}.
     */
    public static double gamma(double a, double k) {
        double aux = 1.0;
        for (int i = 1; i <= k; i++) {
            aux *= Rng.random();
        }
        double whole = -a * StrictMath.log(aux);
        double delta = k - StrictMath.floor(k);
        if (!(k > 0) || !(delta > 0)) {
            return whole;
        }
        return whole + a * gammaBelowOne(delta);
    }

    /** A gamma draw of order {@code delta}, between 0 and 1, and scale 1. */
    private static double gammaBelowOne(double delta) {
        while (true) {
            double x = StrictMath.pow(Rng.random(), 1 / delta);
            double y = StrictMath.pow(Rng.random(), 1 / (1 - delta));
            double sum = x + y;
            if (sum > 0 && sum <= 1) {
                // 1 − u is in (0, 1], so the logarithm is finite
                return -(x / sum) * StrictMath.log(1 - Rng.random());
            }
        }
    }

    /** Uniforme entre {@code v1} e {@code v2}, em qualquer ordem; negativo vira 0. */
    public static double uniform(double v1, double v2) {
        double min;
        double max;
        if (v2 > v1) {
            min = v1;
            max = v2;
        } else {
            min = v2;
            max = v1;
        }
        double p = Rng.random();
        double value = min + (max - min) * p;
        if (value < 0) {
            value = 0;
        }
        return value;
    }
}
