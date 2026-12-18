package br.remoto.cli;

import br.remoto.core.engine.MemoryGuard;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/**
 * The memory guard of the web application, for the command line.
 *
 * <p>Before 4.1.0 the engine kept every sample of every stored series until the end, so the
 * memory of a run grew in a straight line with the simulated time. A run that needed more than the
 * heap printed progress for hours and died of {@code OutOfMemoryError} near the end: a test campaign
 * lost three 30 s force tasks that way, at 90%, after almost two hours each. The stored series now
 * go to disk while the run lasts ({@code SpillScope}), and a 30 s position task finishes with
 * {@code -Xmx1g}; the guard stays for a run that still does not fit, such as a large network in a
 * small heap.
 *
 * <p>{@link MemoryGuard} projects the growth from measurements taken after garbage collections and
 * stops the run as soon as the projection does not fit. The command line runs one simulation at a
 * time in its own JVM, so the projection applies, except in {@code remoto sweep --parallel}
 * (issue #77): there several simulations share the heap, as in the web application, and the
 * projection applies only while one of them runs alone; with more, only the ceiling does, live
 * memory above the limit, whichever run it belongs to. The projection is redone at each
 * measurement, so a run whose activity is steady stops in its first few percent, but a run whose
 * activity grows stops only when the line crosses the limit: on 2026-12-01 a 12 s ramp of the
 * descending drive, under {@code -Xmx4500m}, was stopped at 80%, after 8 minutes, before the
 * series went to disk. When the guard stops a run, the message says how much memory the run
 * needs, which {@code -Xmx} would give it, at which fraction of the simulation it stopped and how
 * long the run took until then; the manifest records the same facts, in English.
 *
 * <p>Results never change: the guard only reads the heap and, when it stops a run, stops it the
 * same way a Ctrl+C does.
 */
final class MemoryLimit {

    /** Exit code of a run stopped for lack of memory. */
    static final int EXIT_CODE = 3;

    /**
     * The fraction of the heap a run may fill. The rest is for the output phase, which copies each
     * series once more while writing it, and for the collector to work in.
     */
    static final double FRACTION = 0.8;

    private static final double GIB = 1024.0 * 1024 * 1024;
    private static final long SECOND = 1_000_000_000L;

    private final MemoryGuard guard;
    private final LongSupplier clock;
    /** The simulations started with {@link #start()} that have not finished. */
    private final AtomicInteger running = new AtomicInteger();
    /** The simulation of {@link #next()} and {@link #progress}, one at a time. */
    private Run current;
    /** The first simulation the guard stopped, or null. */
    private final AtomicReference<Run> stopped = new AtomicReference<>();

    MemoryLimit(MemoryGuard guard) {
        this(guard, System::nanoTime);
    }

    /** @param clock nanoseconds, as {@link System#nanoTime()}; a test gives its own */
    MemoryLimit(MemoryGuard guard, LongSupplier clock) {
        this.guard = guard;
        this.clock = clock;
        next();
    }

    static MemoryLimit ofJvm() {
        return new MemoryLimit(MemoryGuard.ofJvm(FRACTION));
    }

    /**
     * One simulation watched by the guard. Its progress comes from the engine's progress thread of
     * that simulation only, so a run needs no lock of its own.
     */
    final class Run {
        private final MemoryGuard.Watch watch = guard.watch();
        private final long started = clock.getAsLong();
        /** Whether the projection always applies: a simulation of {@link #next()}, alone by construction. */
        private final boolean alone;
        private volatile long elapsedNanos;
        private volatile MemoryGuard.Verdict verdict;

        private Run(boolean alone) {
            this.alone = alone;
        }

        /** Called with the progress of this simulation, from the engine's progress thread. */
        void progress(double fraction) {
            if (verdict == null) {
                MemoryGuard.Verdict v = watch.check(fraction, alone || running.get() <= 1);
                if (v != null) {
                    elapsedNanos = clock.getAsLong() - started;
                    verdict = v;
                    stopped.compareAndSet(null, this);
                }
            }
        }

        /** Whether the guard stopped this simulation. */
        boolean exceeded() {
            return verdict != null;
        }

        /** The facts of {@link MemoryLimit#manifestError()}, for this simulation. */
        String manifestError() {
            return MemoryLimit.manifestError(verdict, elapsedNanos);
        }
    }

    /** Starts watching a new simulation (each run of a sweep or a convergence study is one). */
    void next() {
        current = new Run(true);
        stopped.set(null);
    }

    /** Called with the progress of the running simulation, from the engine's progress thread. */
    void progress(double fraction) {
        current.progress(fraction);
    }

    /**
     * Starts watching a simulation that may run alongside others, those of {@code remoto sweep
     * --parallel}: while it is not the only one between {@code start} and {@link #finish}, the guard
     * applies only its ceiling to it, because the growth of the heap is not that of one run.
     */
    Run start() {
        running.incrementAndGet();
        return new Run(false);
    }

    /** The simulation of {@link #start()} has ended, however it ended. */
    void finish(Run run) {
        running.decrementAndGet();
    }

    /**
     * Whether a simulation must stop because one would not fit in the heap: the running one, or,
     * with simulations side by side, any of them, since they share the heap.
     */
    boolean exceeded() {
        return stopped.get() != null;
    }

    /** The verdict that stopped the run, or null. */
    MemoryGuard.Verdict verdict() {
        Run run = stopped.get();
        return run == null ? null : run.verdict;
    }

    /** What to tell the user when the guard stopped the run. */
    String message() {
        Run run = stopped.get();
        MemoryGuard.Verdict verdict = run.verdict;
        long elapsedNanos = run.elapsedNanos;
        long needed = verdict.neededBytes();
        return String.format(Locale.ROOT,
                "erro: memória insuficiente: esta simulação precisaria de cerca de %d MB, e a JVM deixa uma "
                        + "simulação usar %d MB (%.0f%% de %d MB de heap). Ela foi interrompida em %d%% da "
                        + "simulação, depois de %s de execução. Rode com mais heap, por exemplo: java -Xmx%dg "
                        + "-jar remoto-cli.jar ...",
                megabytes(needed), megabytes(verdict.limitBytes()), FRACTION * 100,
                megabytes(Runtime.getRuntime().maxMemory()), percent(verdict.fraction()),
                duration(elapsedNanos, true), suggestedGigabytes(needed));
    }

    /**
     * The same facts as {@link #message()}, in English, for the {@code error} field of the manifest.
     * It starts with {@link MemoryGuard#PREFIX} and keeps the words the web page reads the two
     * numbers by ("about N MB", "allows N MB").
     */
    String manifestError() {
        Run run = stopped.get();
        return manifestError(run.verdict, run.elapsedNanos);
    }

    private static String manifestError(MemoryGuard.Verdict verdict, long elapsedNanos) {
        return String.format(Locale.ROOT,
                "%s needs about %d MB, this JVM allows %d MB (%.0f%% of a %d MB heap); %s",
                MemoryGuard.PREFIX, megabytes(verdict.neededBytes()), megabytes(verdict.limitBytes()),
                FRACTION * 100, megabytes(Runtime.getRuntime().maxMemory()), verdict.stopped(elapsedNanos));
    }

    /** What to tell the user when the JVM ran out of memory before the guard could measure. */
    static String outOfMemoryMessage() {
        return String.format(Locale.ROOT,
                "erro: a memória acabou (%d MB de heap). Rode com mais heap, por exemplo: java -Xmx%dg -jar "
                        + "remoto-cli.jar ...",
                megabytes(Runtime.getRuntime().maxMemory()),
                Math.max(2, (long) Math.ceil(2 * Runtime.getRuntime().maxMemory() / GIB)));
    }

    /** The smallest whole -Xmx, in GB, under which the run fits in {@link #FRACTION} of the heap. */
    static long suggestedGigabytes(long neededBytes) {
        return Math.max(1, (long) Math.ceil(neededBytes / FRACTION / GIB));
    }

    /** A wall-clock time to the second, as "42 s", "8 min 3 s" or "1 h 45 min" ({@link MemoryGuard#duration}). */
    static String duration(long nanos, boolean portuguese) {
        return portuguese && nanos < SECOND ? "menos de 1 s" : MemoryGuard.duration(nanos);
    }

    private static long percent(double fraction) {
        return Math.round(fraction * 100);
    }

    private static long megabytes(long bytes) {
        return Math.round(bytes / (1024.0 * 1024.0));
    }
}
