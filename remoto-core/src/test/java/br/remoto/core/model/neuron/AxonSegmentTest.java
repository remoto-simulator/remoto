package br.remoto.core.model.neuron;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** The stretch of a motor axon with a conduction of its own (issue #126). */
class AxonSegmentTest {

    /** A stretch from 0.12 to 0.16 m of the end plate, at half the velocity of the axon. */
    private static final AxonSegment HALF = new AxonSegment(0.12, 0.16, 0.5);

    @Test
    void theLengthInsideIsThePartOfTheWayInTheStretch() {
        assertThat(HALF.inside(0, 0.08)).isZero();
        assertThat(HALF.inside(0, 0.2)).isCloseTo(0.04, within(1e-15));
        assertThat(HALF.inside(0.2, 0)).isCloseTo(0.04, within(1e-15));
        assertThat(HALF.inside(0.14, 0.8)).isCloseTo(0.02, within(1e-15));
        assertThat(HALF.inside(0.13, 0.15)).isCloseTo(0.02, within(1e-15));
    }

    /** A way that enters the stretch is stopped; one that only touches an end of it is not. */
    @Test
    void aWayIsBlockedOnlyIfItEntersTheStretch() {
        assertThat(HALF.blocks(0, 0.08)).isFalse();
        assertThat(HALF.blocks(0.08, 0.8)).isTrue();
        assertThat(HALF.blocks(0, 0.12)).isFalse();
        assertThat(HALF.blocks(0.16, 0.8)).isFalse();
        assertThat(HALF.blocks(0, 0.13)).isTrue();
    }

    /**
     * 0.2 m at 50 m/s with 0.04 m of it at 25 m/s: 0.16 m / 50 + 0.04 m / 25 = 4.8 ms, against 4 ms
     * without the stretch; a way outside it takes its length over the velocity, exactly.
     */
    @Test
    void theTimeAddsTheLengthOutsideAndTheLengthInside() {
        assertThat(HALF.conductionMs(0, 0.2, 50)).isCloseTo(4.8, within(1e-12));
        assertThat(HALF.conductionMs(0.2, 0, 50)).isCloseTo(4.8, within(1e-12));
        assertThat(HALF.conductionMs(0, 0.08, 50)).isEqualTo(0.08 / 50 * 1000.0);
        assertThat(new AxonSegment(0.12, 0.16, 1).conductionMs(0, 0.2, 50)).isCloseTo(4.0, within(1e-12));
    }

    @Test
    void badStretchesAreRefused() {
        assertThatThrownBy(() -> new AxonSegment(-0.01, 0.1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AxonSegment(0.1, 0.1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AxonSegment(0.2, 0.1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AxonSegment(0.1, Double.NaN, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AxonSegment(0.1, 0.2, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AxonSegment(0.1, 0.2, 1.2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AxonSegment(0.1, 0.2, Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }
}
