package br.remoto.core.model.random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** The draws of the subject in {@link Rng} (scenario settings "subjectSeed", issue #123). */
class RngSubjectTest {

    @AfterEach
    void forget() {
        Rng.reset();
    }

    /** Without a seed of the subject, its draws are those of the sequence, in the same order. */
    @Test
    void withoutASeedOfTheSubjectNothingChanges() {
        Rng.seed(5);
        double[] plain = {Rng.random(), Rng.random(), Rng.random(), Rng.random()};

        Rng.seed(5);
        double first = Rng.random();
        double second;
        try (Rng.Scope subject = Rng.subject()) {
            second = Rng.random();
        }
        double third = Rng.subjectRandom();
        double fourth = Rng.random();
        assertThat(new double[] {first, second, third, fourth}).containsExactly(plain);
        assertThat(Rng.subjectGenerator("velocity SOL")).isNull();
        assertThat(Rng.subjectIndependent("muap SOL").nextLong()).isEqualTo(Rng.independent("muap SOL").nextLong());
    }

    /**
     * With one, the draws of the subject leave the sequence of the run, which goes on as if they had
     * not been taken, and they are the same whatever the seed of the run.
     */
    @Test
    void theDrawsOfTheSubjectLeaveTheSequenceOfTheRun() {
        Rng.seed(5);
        double[] plain = {Rng.random(), Rng.random()};

        double[] subject = new double[2];
        double[] run = new double[2];
        for (long seed : new long[] {5, 6}) {
            Rng.seed(seed);
            Rng.subjectSeed(9);
            run[0] = Rng.random();
            try (Rng.Scope s = Rng.subject()) {
                subject[0] = Rng.random();
            }
            subject[1] = Rng.subjectRandom();
            run[1] = Rng.random();
            if (seed == 5) {
                assertThat(run).containsExactly(plain);
                assertThat(subject).doesNotContain(plain[0], plain[1]);
            }
        }
        Rng.seed(5);
        Rng.subjectSeed(9);
        double[] again;
        try (Rng.Scope s = Rng.subject()) {
            again = new double[] {Rng.random(), Rng.random()};
        }
        assertThat(again).as("the subject is the same with run seeds 5 and 6").containsExactly(subject);

        Rng.seed(5);
        Rng.subjectSeed(10);
        assertThat(Rng.subjectRandom()).as("another subject").isNotEqualTo(subject[0]);
    }

    @Test
    void theGeneratorsOfTheSubjectFollowItsSeedAndNotThatOfTheRun() {
        Rng.seed(5);
        Rng.subjectSeed(9);
        long velocity = Rng.subjectGenerator("velocity SOL").nextLong();
        long muap = Rng.subjectIndependent("muap SOL").nextLong();
        Rng.seed(6);
        Rng.subjectSeed(9);
        assertThat(Rng.subjectGenerator("velocity SOL").nextLong()).isEqualTo(velocity);
        assertThat(Rng.subjectIndependent("muap SOL").nextLong()).isEqualTo(muap);
        assertThat(Rng.subjectGenerator("velocity TA").nextLong()).as("another purpose").isNotEqualTo(velocity);
        assertThat(Rng.independent("muap SOL").nextLong()).as("independent stays with the run")
                .isNotEqualTo(muap);
    }

    @Test
    void aThreadThatMayNotDrawMayNotDrawForTheSubject() {
        Rng.seed(5);
        Rng.subjectSeed(9);
        Rng.forbidDuring(() -> {
            org.assertj.core.api.Assertions.assertThatThrownBy(Rng::subjectRandom)
                    .isInstanceOf(Rng.ForbiddenDraw.class);
            org.assertj.core.api.Assertions.assertThatThrownBy(Rng::subject)
                    .isInstanceOf(Rng.ForbiddenDraw.class);
        });
    }

    /** A new seed of the run forgets the subject, so a thread reused for another run starts clean. */
    @Test
    void aNewSeedOfTheRunForgetsTheSubject() {
        Rng.seed(5);
        Rng.subjectSeed(9);
        Rng.seed(5);
        double expected = new Random(5).nextDouble();
        assertThat(Rng.subjectRandom()).isEqualTo(expected);
        assertThat(Rng.subjectGenerator("velocity SOL")).isNull();
    }
}
