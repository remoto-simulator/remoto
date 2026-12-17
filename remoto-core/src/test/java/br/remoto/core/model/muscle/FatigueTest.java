package br.remoto.core.model.muscle;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The fatigue of the motor units (scenario settings "muscleFatigue", issue #105), on the protocol of
 * Burke et al. (1973, J Physiol 234:723): trains of 13 pulses at 40 Hz, each lasting 330 ms, one a
 * second, and the fatigue index, the peak force of the 120th train over that of the first. They
 * found it below 0.25 in the FF units and above 0.75 in the FR and S units of the cat
 * gastrocnemius.
 *
 * <p>The units are the middle unit of each type of the medial gastrocnemius of the public scenarios,
 * whose pool runs from S to FF with the values of each type merged with those of the next at the
 * border (JointFactory): the contraction time, the saturation and the twitch–tetanus ratio of the
 * scenario {@code fatigue-mg-stimulation}, and its fatigabilities. They were calibrated so that the
 * middle unit of each type has an index of 0.995 (S), 0.90 (FR) and 0.10 (FF), the ends of Potvin and
 * Fuglevand (2017) and the class of Burke in which they fall; the test pins that the calibration
 * holds, and what does not follow from it: the first and the last unit of each type stay in the
 * class of Burke, and the decline and the slowing.
 */
class FatigueTest {

    private static final double STEP = 0.05;

    /** The fatigabilities of {@code fatigue-mg-stimulation} (1/s). */
    static final double S = 6.5e-5;
    static final double FR = 0.00169;
    static final double FF = 0.0186;

    /** Contraction time, saturation and twitch–tetanus ratio at both ends of each type, as merged. */
    private static final double[][] MG = {
            {110, (100 + 73.5) / 2, 1.0, 0.85, 2.16, 2.49},
            {(100 + 73.5) / 2, (55.5 + 82.3) / 2, 0.85, 0.48, 2.49, 4.25},
            {(55.5 + 82.3) / 2, 56.9, 0.48, 0.43, 4.25, 4.72},
    };

    @Test
    void theFFUnitsTireAndTheSUnitsDoNot() {
        Burke s = burke(0, 0.5, S, 120), fr = burke(1, 0.5, FR, 120), ff = burke(2, 0.5, FF, 120);
        System.out.printf(Locale.ROOT, "fatigue index of the middle unit: S %.3f, FR %.3f, FF %.3f%n",
                s.index(), fr.index(), ff.index());
        assertThat(ff.index()).as("the FF unit loses most of its force").isCloseTo(0.10, within(0.01));
        assertThat(fr.index()).as("the FR unit keeps most of it").isCloseTo(0.90, within(0.01));
        assertThat(s.index()).as("the S unit keeps nearly all").isCloseTo(0.995, within(0.002));
        assertThat(ff.index()).isLessThan(fr.index());
        assertThat(fr.index()).isLessThan(s.index());
    }

    @Test
    void everyUnitStaysInTheClassOfBurke() {
        for (double bias : new double[] {0, 1}) {
            assertThat(burke(2, bias, FF, 120).index()).as("FF at %.0f: below 0.25", bias).isLessThan(0.25);
            assertThat(burke(1, bias, FR, 120).index()).as("FR at %.0f: above 0.75", bias).isGreaterThan(0.75);
            assertThat(burke(0, bias, S, 120).index()).as("S at %.0f: above 0.75", bias).isGreaterThan(0.75);
        }
    }

    /**
     * The decline of the FF unit is nearly linear in time, as the loss of each train is nearly the
     * same; in the unit of Burke (Text-fig. 1) it began only about the 30th train and was steep from
     * then on. The relaxation slows as the force falls, as in their units.
     */
    @Test
    void theFFUnitDeclinesSteadilyAndRelaxesMoreSlowly() {
        Burke ff = burke(2, 0.5, FF, 120);
        System.out.printf(Locale.ROOT, "FF: %.2f at 30 s, %.2f at 60 s, %.2f at 90 s; half relaxation %.0f -> %.0f ms%n",
                ff.relative(30), ff.relative(60), ff.relative(90), ff.halfRelaxation[0], ff.halfRelaxation[119]);
        assertThat(ff.relative(30)).isBetween(0.75, 0.85);
        assertThat(ff.relative(60)).isBetween(0.55, 0.65);
        assertThat(ff.relative(90)).isBetween(0.32, 0.40);
        assertThat(ff.halfRelaxation[119] / ff.halfRelaxation[0]).as("the relaxation slows").isBetween(1.3, 1.6);
    }

    /**
     * With no recovery the loss of the calibrated 2 min repeats: over an hour the S unit tires, where
     * the S unit of Burke et al. (Text-fig. 3) did not change in 60 min, and in 6 min the FR unit
     * keeps less than theirs (Text-fig. 2, from about 30 to about 23 g). A known difference of the
     * model (MODEL-NOTES.md, section 24): if recovery comes in, these numbers move on purpose.
     */
    @Test
    void overMinutesTheSAndFRUnitsTireMoreThanInTheCat() {
        Burke fr = burke(1, 0.5, FR, 360);
        Burke s = burke(0, 0.5, S, 3600);
        System.out.printf(Locale.ROOT, "FR at 6 min %.3f; S at 30 min %.3f, at 60 min %.3f%n",
                fr.relative(360), s.relative(1800), s.relative(3600));
        assertThat(fr.relative(360)).isBetween(0.67, 0.71);
        assertThat(s.relative(3600)).isBetween(0.83, 0.86);
    }

    @Test
    void withoutFatigueTheTrainsRepeat() {
        Burke rested = burke(2, 0.5, 0, 5);
        assertThat(rested.peaks[4]).isCloseTo(rested.peaks[1], within(1e-9));
    }

    @Test
    void theTwitchSlowsByTheSlopeOfPotvinAndFuglevand() {
        Fatigue f = new Fatigue(1);
        assertThat(f.capacity()).isEqualTo(1);
        assertThat(f.contractionFactor()).isEqualTo(1);
        f.spend(1, 500);
        assertThat(f.capacity()).isCloseTo(0.5, within(1e-12));
        assertThat(f.contractionFactor()).isCloseTo(1 + 0.379 * 0.5, within(1e-12));
        assertThat(f.retime()).isTrue();
        assertThat(f.timing()).isCloseTo(1.1895, within(1e-12));
        assertThat(f.retime()).as("nothing moved since").isFalse();
        f.spend(1, 2000);
        assertThat(f.capacity()).as("never below 0").isZero();
        assertThatThrownBy(() -> new Fatigue(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Fatigue(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }

    /** A single twitch with the time of a tired unit peaks later, at the slowed contraction time. */
    @Test
    void theRetimedTwitchPeaksLater() {
        AlphaTwitch tw = new AlphaTwitch();
        tw.reset(STEP, 40);
        tw.retime(40 * 1.2);
        tw.start(0);
        double peak = 0;
        int at = 0;
        for (int i = 1; i < 4000; i++) {
            double v = tw.value(i);
            if (v > peak) {
                peak = v;
                at = i;
            }
        }
        assertThat(at * STEP).isCloseTo(48, within(2 * STEP));
        assertThat(peak).isCloseTo(1, within(1e-3));
    }

    // ------------------------------------------------------------------ support

    private record Burke(double[] peaks, double[] halfRelaxation) {
        double index() {
            return peaks[119] / peaks[0];
        }

        double relative(int second) {
            return peaks[second - 1] / peaks[0];
        }
    }

    /** One unit of type {@code type} (0 S, 1 FR, 2 FF) at {@code bias} of its range, on the trains of Burke. */
    private static Burke burke(int type, double bias, double fatigability, int seconds) {
        List<Double> spikes = new ArrayList<>();
        for (int k = 0; k < seconds; k++) {
            for (int j = 0; j < 13; j++) {
                spikes.add(k * 1000 + 1 + j * 25.0);
            }
        }
        String code = new String[] {"S", "FR", "FF"}[type];
        MotorUnit mu = new MotorUnit(1, code, "MN " + code + " 1", new MotorUnit.EndPlate() {
            public int size() {
                return spikes.size();
            }

            public double spike(int i) {
                return spikes.get(i);
            }
        });
        double[] p = MG[type];
        mu.setTpeak(p[0] + (p[1] - p[0]) * bias);
        mu.setB(p[2] + (p[3] - p[2]) * bias);
        mu.setTwTet(p[4] + (p[5] - p[4]) * bias);
        mu.setGpeak(1);
        if (fatigability > 0) {
            mu.setFatigue(new Fatigue(fatigability));
        }
        CriticallyDampedMuscle muscle = new CriticallyDampedMuscle(new MotorUnit[] {mu}, STEP, STEP);
        int perSecond = (int) Math.round(1000 / STEP);
        double[] peaks = new double[seconds], half = new double[seconds], force = new double[perSecond];
        for (int k = 0; k < seconds; k++) {
            int at = 0;
            for (int i = 0; i < perSecond; i++) {
                muscle.step((k * perSecond + i) * STEP);
                force[i] = muscle.force();
                if (force[i] > peaks[k]) {
                    peaks[k] = force[i];
                    at = i;
                }
            }
            int i = at;
            while (i < perSecond - 1 && force[i] > peaks[k] / 2) {
                i++;
            }
            half[k] = (i - at) * STEP;
        }
        return new Burke(peaks, half);
    }
}
