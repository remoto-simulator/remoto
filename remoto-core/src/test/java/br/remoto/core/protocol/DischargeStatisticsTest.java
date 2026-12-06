package br.remoto.core.protocol;

import br.remoto.core.protocol.DischargeStatistics.Quantity;
import br.remoto.core.protocol.DischargeStatistics.Unit;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** The discharge statistics of each unit: rate, ISI CV and CV₂, on trains whose answer is known. */
class DischargeStatisticsTest {

    private static final double NO_LIMIT = Double.POSITIVE_INFINITY;

    /** One unit (index 7) with the given spike times. */
    private static Unit one(double maxIsiMs, double... times) {
        int[] units = new int[times.length];
        java.util.Arrays.fill(units, 7);
        List<Unit> result = DischargeStatistics.of(units, times, -1, 1e9, maxIsiMs);
        assertThat(result).as("one unit fired, so one unit is reported").hasSize(1);
        return result.get(0);
    }

    @Test
    void aRegularTrainHasItsRateAndNoVariability() {
        Unit u = one(NO_LIMIT, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000);

        assertThat(u.unit()).isEqualTo(7);
        assertThat(u.spikes()).isEqualTo(10);
        assertThat(u.intervals()).as("ten spikes are nine intervals").isEqualTo(9);
        assertThat(u.rateHz()).as("an interval of 100 ms is 10 Hz").isCloseTo(10, within(1e-12));
        assertThat(u.isiCv()).as("equal intervals have no variability").isCloseTo(0, within(1e-12));
        assertThat(u.cv2()).as("equal intervals have no variability").isCloseTo(0, within(1e-12));
    }

    @Test
    void theThreeQuantitiesOfAHandComputedTrain() {
        // intervals of 20, 40, 20 and 40 ms
        Unit u = one(NO_LIMIT, 10, 30, 70, 90, 130);

        assertThat(u.isiMeanMs()).isCloseTo(30, within(1e-12));
        assertThat(u.rateHz()).as("the rate is 1000 / mean interval, not the mean of the instantaneous rates")
                .isCloseTo(1000.0 / 30, within(1e-12));
        assertThat(u.isiSdMs()).as("the standard deviation divides by n − 1: sqrt(400 / 3)")
                .isCloseTo(Math.sqrt(400.0 / 3), within(1e-12));
        assertThat(u.isiCv()).isCloseTo(Math.sqrt(400.0 / 3) / 30, within(1e-12));
        assertThat(u.pairs()).isEqualTo(3);
        assertThat(u.cv2()).as("every pair is 20 and 40 ms: 2·20 / 60").isCloseTo(2.0 / 3, within(1e-12));
    }

    @Test
    void aPauseIsNotAnIntervalAndBreaksThePairs() {
        // intervals of 20, 20, 20, 500, 20 and 40 ms
        double[] times = {10, 30, 50, 70, 570, 590, 630};

        Unit all = one(NO_LIMIT, times);
        assertThat(all.intervals()).isEqualTo(6);
        assertThat(all.pairs()).isEqualTo(5);
        assertThat(all.cv2()).as("without a limit the pause counts, in two pairs")
                .isCloseTo((2 * (2 * 480.0 / 520) + 2.0 / 3) / 5, within(1e-12));

        Unit steady = one(300, times);
        assertThat(steady.intervals()).as("the interval of 500 ms is a pause, left out").isEqualTo(5);
        assertThat(steady.pairs()).as("the two pairs the pause would join are left out too").isEqualTo(3);
        assertThat(steady.cv2()).isCloseTo((2.0 / 3) / 3, within(1e-12));
        assertThat(steady.isiMeanMs()).isCloseTo(24, within(1e-12));
        assertThat(steady.spikes()).as("the spikes are all still counted").isEqualTo(7);
    }

    @Test
    void aSlowDriftOfTheRateInflatesTheCvAndHardlyMovesCv2() {
        // intervals from 10 to 30 ms, one more millisecond each time: a rate that only drifts
        double[] times = new double[22];
        times[0] = 5;
        for (int i = 1; i < times.length; i++) {
            times[i] = times[i - 1] + 9 + i;
        }
        Unit u = one(NO_LIMIT, times);

        assertThat(u.isiCv()).as("the drift alone gives a CV near 0.31").isGreaterThan(0.3);
        assertThat(u.cv2()).as("CV₂ compares each interval with the next, 1 ms apart, and stays near 0.05:"
                + " it is why the measure exists").isLessThan(0.06);
    }

    @Test
    void aPoissonTrainHasCvAndCv2OfOne() {
        Random random = new Random(22);
        double[] times = new double[20_001];
        for (int i = 1; i < times.length; i++) {
            times[i] = times[i - 1] - 50 * Math.log(1 - random.nextDouble());
        }
        Unit u = one(NO_LIMIT, times);

        assertThat(u.rateHz()).as("exponential intervals of 50 ms on average").isCloseTo(20, within(0.5));
        assertThat(u.isiCv()).as("the CV of an exponential distribution is 1").isCloseTo(1, within(0.03));
        assertThat(u.cv2()).as("CV₂ is scaled so that a Poisson train gives 1 (Holt et al., 1996)")
                .isCloseTo(1, within(0.03));
    }

    @Test
    void aUnitWithFewerThanThreeIntervalsIsNotMeasured() {
        // unit 1: three spikes (two intervals); unit 2: four spikes (three intervals); unit 3: one spike
        int[] units = {1, 2, 1, 2, 1, 2, 3, 2};
        double[] times = {10, 15, 60, 65, 110, 115, 120, 165};
        List<Unit> result = DischargeStatistics.of(units, times, 0, 1000, NO_LIMIT);

        assertThat(result).extracting(Unit::unit).as("every unit that fired, in the order of the index")
                .containsExactly(1, 2, 3);
        assertThat(result.get(0).measured()).as("two intervals are not enough").isFalse();
        assertThat(result.get(0).rateHz()).as("a unit that is not measured has no rate, not a rate of zero").isNaN();
        assertThat(result.get(0).cv2()).isNaN();
        assertThat(result.get(1).measured()).isTrue();
        assertThat(result.get(1).rateHz()).isCloseTo(20, within(1e-12));
        assertThat(result.get(2).measured()).isFalse();
        assertThat(DischargeStatistics.values(result, Quantity.RATE))
                .as("the summaries across units take only the measured ones").containsExactly(20.0);
    }

    @Test
    void theWindowIsOpenAtTheStartAndTheSpikesMayComeInAnyOrder() {
        int[] units = {4, 4, 4, 4, 4, 4};
        double[] times = {500, 100, 400, 200, 300, 600};
        List<Unit> result = DischargeStatistics.of(units, times, 100, 500, NO_LIMIT);

        assertThat(result.get(0).spikes()).as("(100, 500]: the spike at 100 ms is out, the one at 500 ms is in,"
                + " as in the count of spikes of a measure").isEqualTo(4);
        assertThat(result.get(0).intervals()).isEqualTo(3);
        assertThat(result.get(0).rateHz()).as("sorted, the intervals are 100 ms each").isCloseTo(10, within(1e-12));
        assertThat(DischargeStatistics.of(units, times, 1000, 2000, NO_LIMIT)).as("no spike, no unit").isEmpty();
    }

    @Test
    void theLongestIntervalMustBePositive() {
        assertThatThrownBy(() -> DischargeStatistics.of(new int[0], new double[0], 0, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DischargeStatistics.of(new int[0], new double[0], 0, 1, Double.NaN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theSummariesAcrossUnits() {
        double[] values = {4, 1, 3, 10};

        assertThat(DischargeStatistics.median(values)).as("an even count takes the middle two").isEqualTo(3.5);
        assertThat(DischargeStatistics.median(new double[] {4, 1, 10})).isEqualTo(4);
        assertThat(DischargeStatistics.mean(values)).isCloseTo(4.5, within(1e-12));
        assertThat(DischargeStatistics.sd(values)).as("n − 1: sqrt(45 / 3)").isCloseTo(Math.sqrt(15), within(1e-12));
        assertThat(values).as("the median does not reorder the values it is given").containsExactly(4, 1, 3, 10);
        assertThat(DischargeStatistics.median(new double[0])).as("no unit measured: undefined, not zero").isNaN();
        assertThat(DischargeStatistics.mean(new double[0])).isNaN();
        assertThat(DischargeStatistics.sd(new double[] {5})).as("one unit has no spread across units").isNaN();
    }
}
