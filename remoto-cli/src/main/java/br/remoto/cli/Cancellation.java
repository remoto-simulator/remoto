package br.remoto.cli;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The cancellation of a run of the command line, by Ctrl+C.
 *
 * <p>It exists because the engine asks {@code RunContext.isCancelled()} from the virtual thread that
 * follows the progress, and not from the thread that called {@code run}. While the command line
 * answered {@code Thread.currentThread().isInterrupted()}, it read the flag of the watcher's own
 * thread: the cancellation was dead code, and the only way to stop a simulation was to kill the JVM,
 * which left the manifest in {@code RUNNING} for good. The answer has to come from a shared state,
 * which is what this class holds.
 *
 * <p>The shutdown hook waits for the main thread to end, up to a limit: without that wait the JVM
 * would exit before the manifest is written, and a cancelled run would look the same as one still
 * running.
 */
final class Cancellation {

    /** How long the shutdown waits for the main thread to write the manifest. */
    private static final long CLEANUP_MS = 10_000;

    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final Thread hook;

    private Cancellation() {
        Thread main = Thread.currentThread();
        this.hook = new Thread(() -> {
            cancelled.set(true);
            try {
                main.join(CLEANUP_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "cancel-simulation");
    }

    /** Ties Ctrl+C to the cancellation. Call it from the thread that will run the simulation. */
    static Cancellation onShutdown() {
        Cancellation c = new Cancellation();
        Runtime.getRuntime().addShutdownHook(c.hook);
        return c;
    }

    boolean cancelled() {
        return cancelled.get();
    }

    /** Cancels without Ctrl+C (used by the tests). */
    void cancel() {
        cancelled.set(true);
    }

    /** Removes the hook when the run ends by itself. */
    void close() {
        try {
            Runtime.getRuntime().removeShutdownHook(hook);
        } catch (IllegalStateException alreadyShuttingDown) {
            // the JVM is already exiting: the hook is running and there is nothing to remove
        }
    }
}
