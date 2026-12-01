package br.remoto.cli;

import br.remoto.core.engine.MemoryGuard;

import java.util.Locale;
import java.util.function.LongSupplier;

/**
 * The memory guard of the web application, for the command line.
 *
 * <p>The engine keeps every sample of every stored series until the end, so the memory of a run
 * grows in a straight line with the simulated time. A run that needs more than the heap printed
 * progress for hours and died of {@code OutOfMemoryError} near the end: a test campaign lost three
 * 30 s force tasks that way, at 90%, after almost two hours each. The task needs about 8 GB, and the
 * default heap is a quarter of the RAM, 4 GB on a 16 GB machine.
 *
 * <p>{@link MemoryGuard} projects the growth from measurements taken after garbage collections and
 * stops the run as soon as the projection does not fit. The command line runs one simulation at a
 * time in its own JVM, so the projection always applies. The projection is redone at each
 * measurement, so a run whose activity is steady stops in its first few percent, but a run whose
 * activity grows stops only when the line crosses the limit: on 2026-12-01 a 12 s ramp of the
 * descending drive, under {@code -Xmx4500m}, was stopped at 80%, after 8 minutes. When the guard
 * stops a run, the message says how much memory the run needs, which {@code -Xmx} would give it,
 * at which fraction of the simulation it stopped and how long the run took until then; the
 * manifest records the same facts, in English.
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
    private MemoryGuard.Watch watch;
    private long started;
    private volatile long elapsedNanos;
    private volatile MemoryGuard.Verdict verdict;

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

    /** Starts watching a new simulation (each run of a sweep or a convergence study is one). */
    void next() {
        watch = guard.watch();
        started = clock.getAsLong();
        verdict = null;
    }

    /** Called with the progress of the running simulation, from the engine's progress thread. */
    void progress(double fraction) {
        if (verdict == null) {
            MemoryGuard.Verdict v = watch.check(fraction, true);
            if (v != null) {
                elapsedNanos = clock.getAsLong() - started;
                verdict = v;
            }
        }
    }

    /** Whether the running simulation must stop, because it would not fit in the heap. */
    boolean exceeded() {
        return verdict != null;
    }

    /** The verdict that stopped the run, or null. */
    MemoryGuard.Verdict verdict() {
        return verdict;
    }

    /** What to tell the user when the guard stopped the run. */
    String message() {
        long needed = verdict.neededBytes();
        return String.format(Locale.ROOT,
                "erro: memória insuficiente: esta simulação precisaria de cerca de %d MB, e a JVM deixa uma "
                        + "simulação usar %d MB (%.0f%% de %d MB de heap). Ela foi interrompida aos %d%% da "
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
        return String.format(Locale.ROOT,
                "%s needs about %d MB, this JVM allows %d MB (%.0f%% of a %d MB heap); stopped at %d%% of the "
                        + "simulation, after %s",
                MemoryGuard.PREFIX, megabytes(verdict.neededBytes()), megabytes(verdict.limitBytes()),
                FRACTION * 100, megabytes(Runtime.getRuntime().maxMemory()), percent(verdict.fraction()),
                duration(elapsedNanos, false));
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

    /** A wall-clock time to the second, as "42 s", "8 min 3 s" or "1 h 45 min". */
    static String duration(long nanos, boolean portuguese) {
        long s = nanos / SECOND;
        if (s < 1) {
            return portuguese ? "menos de 1 s" : "less than 1 s";
        }
        if (s < 60) {
            return s + " s";
        }
        if (s < 3600) {
            return s / 60 + " min " + s % 60 + " s";
        }
        return s / 3600 + " h " + s % 3600 / 60 + " min";
    }

    private static long percent(double fraction) {
        return Math.round(fraction * 100);
    }

    private static long megabytes(long bytes) {
        return Math.round(bytes / (1024.0 * 1024.0));
    }
}
