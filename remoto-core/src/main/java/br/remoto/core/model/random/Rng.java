package br.remoto.core.model.random;

import java.util.Random;

/**
 * A fonte de aleatoriedade das simulações: um gerador por thread.
 *
 * <p>Quem roda uma simulação fixa a semente com {@link #seed(long)} e obtém resultados
 * reprodutíveis; sem semente, o comportamento é o dos antigos {@code Math.random()} e
 * {@code new Random()}. Os sorteios têm de acontecer sempre na mesma ordem: a atualização
 * paralela dos neurônios marca as threads de trabalho com {@link #forbid()}.
 */
public final class Rng {

    private static final ThreadLocal<Random> CURRENT = ThreadLocal.withInitial(Random::new);

    /** The seed of the simulation of this thread, for {@link #independent(String)}; null without one. */
    private static final ThreadLocal<Long> SEED = new ThreadLocal<>();

    /**
     * The seed of the subject of this thread (scenario settings "subjectSeed", issue #123), for
     * {@link #subjectIndependent(String)}; null without one.
     */
    private static final ThreadLocal<Long> SUBJECT_SEED = new ThreadLocal<>();

    /** The generator of the draws of the subject, from {@link #SUBJECT_SEED}; null without one. */
    private static final ThreadLocal<Random> SUBJECT = new ThreadLocal<>();

    /** What {@link #subject()} gives back without a subject seed: nothing to undo. */
    private static final Scope NO_SCOPE = () -> { };

    /** Para threads que não podem sortear. */
    private static final Random FORBIDDEN = new Random(0) {
        private static final long serialVersionUID = 1L;

        @Override
        protected int next(int bits) {
            throw new ForbiddenDraw();
        }
    };

    /**
     * Uma thread marcada com {@link #forbid()} tentou sortear. É um Error para que os
     * {@code catch (Exception)} do código original não o engulam.
     */
    public static final class ForbiddenDraw extends Error {
        private static final long serialVersionUID = 1L;

        ForbiddenDraw() {
            super("random draw outside the simulation thread");
        }
    }

    private Rng() {
    }

    /** Torna reprodutível a sequência da thread atual. Esquece a semente do sujeito. */
    public static void seed(long seed) {
        CURRENT.set(new Random(seed));
        SEED.set(seed);
        SUBJECT_SEED.remove();
        SUBJECT.remove();
    }

    /**
     * Gives the draws of the subject a seed of their own (scenario settings "subjectSeed", issue
     * #123), after {@link #seed(long)}: the draws that build the subject, made inside
     * {@link #subject()}, by {@link #subjectRandom()} or from {@link #subjectIndependent(String)},
     * leave the sequence of the simulation and follow this seed, so the same subject comes back
     * whatever the seed of the run. Without this call those draws stay where they always were.
     */
    public static void subjectSeed(long seed) {
        SUBJECT_SEED.set(seed);
        SUBJECT.set(new Random(derived(seed, "subject")));
    }

    /** Volta a um gerador sem semente. */
    public static void reset() {
        CURRENT.remove();
        SEED.remove();
        SUBJECT_SEED.remove();
        SUBJECT.remove();
    }

    /**
     * A generator of its own for one purpose, derived from the seed of the simulation and not from
     * its sequence: what is drawn from it changes no other random number of the simulation, and it
     * still changes with the seed. Without a seed, an unseeded generator.
     *
     * @param purpose names the use, so that two uses do not share their numbers
     */
    public static Random independent(String purpose) {
        Long seed = SEED.get();
        return seed == null ? new Random() : new Random(derived(seed, purpose));
    }

    /**
     * {@link #independent(String)} for one of many members of a purpose, each with a generator of
     * its own (the motoneurons of a pool, whose parallel update then draws the same numbers in any
     * order). The seed of each member is that of the purpose, mixed, plus the member times the golden
     * ratio, mixed again (the steps of SplitMix64, Steele, Lea and Flood, 2014), for two reasons:
     * {@code java.util.Random} gives nearly the same first numbers to seeds that differ by little, so
     * with the members numbered into the purpose the first draw of 900 motoneurons covered less than
     * a tenth of the unit interval; and without the first mix, member m + 1 of one seed of the run is
     * member m of the next seed. Without a seed, an unseeded generator.
     *
     * @param purpose names the use, so that two uses do not share their numbers
     * @param member  the member, from 0 or 1 on, as the caller numbers them
     */
    public static Random independent(String purpose, int member) {
        Long seed = SEED.get();
        return seed == null ? new Random() : new Random(mix(mix(derived(seed, purpose)) + member * 0x9E3779B97F4A7C15L));
    }

    /** The finalizer of SplitMix64: every bit of the input moves the output. */
    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * {@link #independent(String)} for a property of the subject: derived from the seed of the
     * subject when there is one, and otherwise exactly {@link #independent(String)}.
     */
    public static Random subjectIndependent(String purpose) {
        Long seed = SUBJECT_SEED.get();
        return seed == null ? independent(purpose) : new Random(derived(seed, purpose));
    }

    /**
     * A generator for a property of the subject that, without a seed of the subject, has a fixed
     * generator of its own (the truncated Gaussian of the velocities): derived from the seed of the
     * subject, or null without one, for the caller to keep its own.
     */
    public static Random subjectGenerator(String purpose) {
        Long seed = SUBJECT_SEED.get();
        return seed == null ? null : new Random(derived(seed, purpose));
    }

    /**
     * Draws of the subject: until {@link Scope#close()}, every draw of this thread comes from the
     * generator of the subject, when there is a seed of the subject; without one this does nothing
     * and the draws stay in the sequence of the simulation. Use it in a try-with-resources, around
     * the draws that build the subject and nothing else.
     */
    public static Scope subject() {
        Random subject = SUBJECT.get();
        if (subject == null) {
            return NO_SCOPE;
        }
        Random before = CURRENT.get();
        if (before == FORBIDDEN) {
            throw new ForbiddenDraw();
        }
        CURRENT.set(subject);
        return () -> CURRENT.set(before);
    }

    /** One uniform number in [0, 1) of the subject: {@link #random()} inside {@link #subject()}. */
    public static double subjectRandom() {
        Random subject = SUBJECT.get();
        Random current = CURRENT.get();
        // a thread that may not draw may not draw for the subject either
        return (subject == null || current == FORBIDDEN ? current : subject).nextDouble();
    }

    /** The end of a {@link #subject()}: gives the thread back the generator it had. */
    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    /** The seed of a generator of its own, from a seed and the name of its use. */
    private static long derived(long seed, String purpose) {
        return seed * 0x9E3779B97F4A7C15L + purpose.hashCode();
    }

    /** Faz qualquer sorteio na thread atual falhar ({@link ForbiddenDraw}). */
    public static void forbid() {
        CURRENT.set(FORBIDDEN);
    }

    /**
     * Roda {@code body} com os sorteios proibidos nesta thread e devolve, no fim, o gerador que
     * ela tinha.
     *
     * <p>Existe porque a thread que coordena a atualização paralela também processa blocos de
     * neurônios, depois de rodar o laço sequencial — onde sortear é legítimo e necessário. Sem
     * isto, um sorteio indevido num neurônio paralelo só era detectado quando o bloco calhava de
     * cair numa thread de trabalho, de modo que a proteção valia por sorteio e por execução, e
     * não sempre.
     */
    public static void forbidDuring(Runnable body) {
        Random before = CURRENT.get();
        CURRENT.set(FORBIDDEN);
        try {
            body.run();
        } finally {
            CURRENT.set(before);
        }
    }

    /** Um número uniforme em [0, 1), no lugar de {@code Math.random()}. */
    public static double random() {
        return CURRENT.get().nextDouble();
    }

    /** Um gerador derivado da sequência atual, no lugar de {@code new Random()}. */
    public static Random newRandom() {
        return new Random(CURRENT.get().nextLong());
    }
}
