package br.remoto.cli;

import br.remoto.core.engine.MemoryGuard;

import java.util.Locale;

/**
 * The memory guard of the web application, for the command line.
 *
 * <p>The engine keeps every sample of every stored series until the end, so the memory of a run
 * grows in a straight line with the simulated time. A run that needs more than the heap printed
 * progress for hours and died of {@code OutOfMemoryError} near the end: a test campaign lost three
 * 30 s force tasks that way, at 90%, after almost two hours each. The task needs about 6 GB, and the
 * default heap is a quarter of the RAM, 4 GB on a 16 GB machine.
 *
 * <p>{@link MemoryGuard} projects the growth from measurements taken after garbage collections and
 * stops the run in its first few percent when the projection does not fit. The command line runs
 * one simulation at a time in its own JVM, so the projection always applies. When it stops a run,
 * the message says how much memory the run needs and which {@code -Xmx} would give it.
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

    private final MemoryGuard guard;
    private MemoryGuard.Watch watch;
    private volatile MemoryGuard.Verdict verdict;

    MemoryLimit(MemoryGuard guard) {
        this.guard = guard;
        this.watch = guard.watch();
    }

    static MemoryLimit ofJvm() {
        return new MemoryLimit(MemoryGuard.ofJvm(FRACTION));
    }

    /** Starts watching a new simulation (each run of a sweep or a convergence study is one). */
    void next() {
        watch = guard.watch();
        verdict = null;
    }

    /** Called with the progress of the running simulation, from the engine's progress thread. */
    void progress(double fraction) {
        if (verdict == null) {
            MemoryGuard.Verdict v = watch.check(fraction, true);
            if (v != null) {
                verdict = v;
            }
        }
    }

    /** Whether the running simulation must stop, because it would not fit in the heap. */
    boolean exceeded() {
        return verdict != null;
    }

    /** The verdict that stopped the run, for the manifest, or null. */
    MemoryGuard.Verdict verdict() {
        return verdict;
    }

    /** What to tell the user when the guard stopped the run. */
    String message() {
        long needed = verdict.neededBytes();
        return String.format(Locale.ROOT,
                "erro: memória insuficiente: esta simulação precisaria de cerca de %d MB, e a JVM deixa uma "
                        + "simulação usar %d MB (%.0f%% de %d MB de heap). Ela foi interrompida no começo, "
                        + "antes de gastar o tempo todo. Rode com mais heap, por exemplo: java -Xmx%dg -jar "
                        + "remoto-cli.jar ...",
                megabytes(needed), megabytes(verdict.limitBytes()), FRACTION * 100,
                megabytes(Runtime.getRuntime().maxMemory()), suggestedGigabytes(needed));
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

    private static long megabytes(long bytes) {
        return Math.round(bytes / (1024.0 * 1024.0));
    }
}
