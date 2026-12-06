package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** The geometric coverage: its properties, and two values worked out outside this code. */
class GeometricCoverageTest {

    private static final double[] REFERENCE = {8.2, 9.1, 9.8, 10.4, 10.9, 11.3, 11.8, 12.6, 13.5, 15.0};
    private static final double[] SIMULATED = {10.0, 11.0, 12.0, 12.5, 13.0, 14.0, 15.5, 17.0};

    @Test
    void aDistributionCoversItselfCompletely() {
        assertThat(GeometricCoverage.percent(REFERENCE, REFERENCE)).isCloseTo(100, within(1e-9));
    }

    @Test
    void distributionsFarApartDoNotCoverEachOther() {
        double[] far = {108.2, 109.1, 109.8, 110.4, 110.9};

        assertThat(GeometricCoverage.percent(REFERENCE, far)).isLessThan(1e-6);
    }

    /**
     * The same two samples through {@code scipy.stats.gaussian_kde} with its default bandwidth, each
     * density divided by its maximum, and the trapezoid rule on 200 001 points from −10 to 40. A
     * change here means the densities or the normalisation changed, and every coverage with them.
     */
    @Test
    void theValuesAgreeWithTheSameDefinitionComputedWithScipy() {
        assertThat(GeometricCoverage.bandwidth(REFERENCE)).as("Scott's rule, as scipy applies it")
                .isCloseTo(1.298607706, within(1e-8));
        assertThat(GeometricCoverage.bandwidth(SIMULATED)).isCloseTo(1.524486501, within(1e-8));
        assertThat(GeometricCoverage.percent(REFERENCE, SIMULATED)).as("the reference covered by the simulation")
                .isCloseTo(76.5572279, within(0.01));
        assertThat(GeometricCoverage.percent(SIMULATED, REFERENCE)).as("the simulation covered by the reference")
                .isCloseTo(68.2674621, within(0.01));
    }

    /**
     * A reference half as wide as the simulation and centred on it: the simulation covers all of it,
     * and it covers half of the simulation (the two densities have the same shape, one at twice the
     * scale of the other).
     */
    @Test
    void aWiderSimulationCoversTheReferenceAndNotTheOtherWayRound() {
        double[] narrow = {9, 9.5, 10, 10.5, 11};
        double[] wide = {8, 9, 10, 11, 12};

        assertThat(GeometricCoverage.percent(narrow, wide)).as("simulating more than what was recorded loses"
                + " nothing: the measure asks how much of the reference is reproduced").isCloseTo(100, within(1e-6));
        assertThat(GeometricCoverage.percent(wide, narrow)).as("a simulation half as wide covers half")
                .isCloseTo(50, within(0.01));
    }

    @Test
    void theCoverageDoesNotDependOnTheUnitOfTheQuantity() {
        double[] reference = new double[REFERENCE.length];
        double[] simulated = new double[SIMULATED.length];
        for (int i = 0; i < reference.length; i++) {
            reference[i] = 0.001 * REFERENCE[i] - 3;
        }
        for (int i = 0; i < simulated.length; i++) {
            simulated[i] = 0.001 * SIMULATED[i] - 3;
        }

        assertThat(GeometricCoverage.percent(reference, simulated)).as("the same samples, shifted and in another"
                + " unit").isCloseTo(GeometricCoverage.percent(REFERENCE, SIMULATED), within(1e-6));
    }

    @Test
    void theCurvesComeWithTheCoverageAndPeakAtOne() {
        GeometricCoverage.Result r = GeometricCoverage.of(REFERENCE, SIMULATED);

        assertThat(r.x()).hasSameSizeAs(r.reference()).hasSameSizeAs(r.simulated());
        assertThat(java.util.Arrays.stream(r.reference()).max().orElseThrow()).isCloseTo(1, within(1e-12));
        assertThat(java.util.Arrays.stream(r.simulated()).max().orElseThrow()).isCloseTo(1, within(1e-12));
        assertThat(r.x()[0]).as("the grid starts four bandwidths before the smallest value")
                .isLessThan(8.2 - 4 * 1.29);
        assertThat(r.reference()[0]).as("and the density is negligible there").isLessThan(1e-3);
        assertThat(r.x()[r.x().length - 1]).isGreaterThan(17.0 + 4 * 1.52);
    }

    @Test
    void aSimulationWithoutADistributionHasNoCoverage() {
        assertThat(GeometricCoverage.percent(REFERENCE, new double[0])).as("no unit measured: the coverage is"
                + " undefined, and a zero would read as simulated and found elsewhere").isNaN();
        assertThat(GeometricCoverage.percent(REFERENCE, new double[] {11})).as("one unit has no density").isNaN();
        assertThat(GeometricCoverage.percent(REFERENCE, new double[] {11, 11, 11})).as("equal values have no"
                + " bandwidth").isNaN();
        assertThat(GeometricCoverage.percent(REFERENCE, new double[] {Double.NaN, 10, 12})).as("a NaN is not a"
                + " value: the other two make the density").isBetween(0.0, 100.0);
        assertThat(GeometricCoverage.of(REFERENCE, new double[0]).reference()).as("the reference is still drawn")
                .isNotEmpty();
    }

    @Test
    void aReferenceWithoutADistributionIsRefused() {
        assertThatThrownBy(() -> GeometricCoverage.percent(new double[] {11}, SIMULATED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least two different values");
        assertThatThrownBy(() -> GeometricCoverage.percent(new double[] {11, 11, 11}, SIMULATED))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GeometricCoverage.percent(new double[0], SIMULATED))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
