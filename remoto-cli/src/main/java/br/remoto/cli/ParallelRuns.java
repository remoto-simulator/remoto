package br.remoto.cli;

import br.remoto.core.engine.SimulationCancelledException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

/**
 * The simulations of a batch, up to P at once ({@code remoto sweep --parallel}, issue #77), with
 * their results in the order of the batch, whatever the order in which they end.
 *
 * <p>With P = 1 every simulation runs on the calling thread, one after another, as the batch ran
 * before the option: the first one that fails stops the batch. With more, each runs on a thread of
 * a pool of P, and they start in the order of the batch. The first one that fails raises the flag
 * {@code stop}, which the listeners of the others read as a cancellation, so the running ones stop
 * at their next check and the ones not started never start; this method returns only after every
 * simulation it started has ended, so that none is still writing when the batch reports.
 *
 * <p>The results cannot depend on P: each simulation draws from the random source of its own
 * thread ({@code Rng} keeps one per thread, as the web application relies on to run several at
 * once), and its result goes to its own place in the list.
 */
final class ParallelRuns {

    private ParallelRuns() {
    }

    /**
     * Runs {@code task} for 0 to {@code n} - 1, up to {@code p} at once.
     *
     * @param stop raised when a simulation fails; the listeners of the others must read it as a
     *     cancellation
     * @return the results, in the order of the indices
     * @throws SimulationCancelledException when the batch was cancelled or stopped, and no
     *     simulation failed otherwise
     * @throws RuntimeException the failure of the first simulation, in the order of the batch, that
     *     failed for another reason than being stopped; an {@link Error} likewise
     */
    static <T> List<T> run(int n, int p, IntFunction<T> task, AtomicBoolean stop) {
        List<T> results = new ArrayList<>(n);
        if (p <= 1) {
            for (int i = 0; i < n; i++) {
                results.add(task.apply(i));
            }
            return results;
        }
        AtomicInteger number = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(p, n),
                r -> new Thread(r, "remoto-sweep-" + number.incrementAndGet()));
        List<Future<T>> futures = new ArrayList<>(n);
        try {
            for (int i = 0; i < n; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    if (stop.get()) {
                        throw new SimulationCancelledException();
                    }
                    try {
                        return task.apply(index);
                    } catch (Throwable failure) {
                        // raised here, not where the results are collected in order: run 1 may
                        // still be running long after run 2 failed
                        stop.set(true);
                        throw failure;
                    }
                }));
            }
            Throwable failure = null;
            boolean interrupted = false;
            for (Future<T> future : futures) {
                while (true) {
                    try {
                        results.add(future.get());
                        break;
                    } catch (ExecutionException e) {
                        stop.set(true);
                        Throwable cause = e.getCause();
                        // the first real failure wins over the stops it caused in the others
                        if (failure == null || failure instanceof SimulationCancelledException
                                && !(cause instanceof SimulationCancelledException)) {
                            failure = cause;
                        }
                        results.add(null);
                        break;
                    } catch (InterruptedException e) {
                        // the simulations stop at the flag; this thread still waits for them to end
                        stop.set(true);
                        interrupted = true;
                    }
                }
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
            if (failure instanceof RuntimeException r) {
                throw r;
            }
            if (failure instanceof Error error) {
                throw error;
            }
            if (failure != null) {
                throw new IllegalStateException(failure);
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
