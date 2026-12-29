package br.remoto.core.simulation.util;

import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The file where the stored series of one run go while the run lasts.
 *
 * <p>Every stored series grew in memory until the end of the run: the signals of the marked
 * neurons, the force of the marked motor units, the muscle and joint series. Memory grew in a
 * straight line with the simulated time, and a 30 s position task held about 6.5 GB, 175 million
 * {@link Signal} objects among them, which no default heap holds (campaign, "memory"; the CLI
 * guard of {@code MemoryGuard} only stopped such a run early). While a scope is open on a thread,
 * the series created on it ({@link DoubleSeries}, {@link SignalLog}) keep only their last few
 * thousand samples in memory and write each full block here; reading them back after the run
 * reads the blocks from the file. The bits written are the bits read: results do not change.
 *
 * <p>One file per run, shared by all its series: each block is appended at its own position,
 * which the series records. Writing and reading by position are safe from several threads (the
 * neurons of a step are updated in parallel, each writing its own series). The file is deleted
 * when the scope is closed. It is opened with {@code DELETE_ON_CLOSE} as well, so that a process
 * that dies does not leave it behind: on Linux and macOS the JDK removes the name from the
 * directory right after opening (the data lives on through the open channel), on Windows when the
 * channel is closed. So whether the file can be seen in the directory during the run depends on
 * the system; {@link #bytes()} does not.
 *
 * <p>A series created with no scope open (a unit test that builds the model by hand) keeps its
 * blocks in memory, as all of them did before.
 */
public final class SpillScope implements AutoCloseable {

    /** What a stored series holds, for a run that does not keep all of them (issue #255). */
    public enum Kind {
        /** The muscles, the tendons, the receptors and the joint. */
        MECHANICS,
        /** The potentials, the conductances and the injected current of the marked neurons. */
        MEMBRANE
    }

    private static final ThreadLocal<SpillScope> CURRENT = new ThreadLocal<>();

    private final Path file;
    private final FileChannel channel;
    private final AtomicLong end = new AtomicLong();
    private final SpillScope previous;
    private final Thread owner;
    private final Set<Kind> discarded;
    private volatile boolean closed;

    private SpillScope(Path file, FileChannel channel, SpillScope previous, Set<Kind> discarded) {
        this.file = file;
        this.channel = channel;
        this.previous = previous;
        this.owner = Thread.currentThread();
        this.discarded = Set.copyOf(discarded);
    }

    /**
     * Opens a scope on this thread: the series created on it, until {@link #close()}, write their
     * full blocks to a new file in {@code directory}.
     *
     * @param directory where the file goes; null for the system's temporary directory. A
     *                  directory on disk is better than a {@code /tmp} kept in memory, which some
     *                  systems have: there the file would take the memory it is meant to free.
     */
    public static SpillScope open(Path directory) {
        return open(directory, Set.of());
    }

    /**
     * As {@link #open(Path)}, for a run that does not save some of the series: those of the
     * {@code discarded} kinds take no sample, neither in memory nor in the file, and read as empty.
     * The model writes its series and never reads them during the run, so nothing else changes.
     */
    public static SpillScope open(Path directory, Set<Kind> discarded) {
        try {
            Path dir = directory != null ? directory : Path.of(System.getProperty("java.io.tmpdir"));
            Files.createDirectories(dir);
            Path file = Files.createTempFile(dir, ".remoto-series-", ".tmp");
            FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE,
                    StandardOpenOption.DELETE_ON_CLOSE);
            SpillScope scope = new SpillScope(file, channel, CURRENT.get(), discarded);
            CURRENT.set(scope);
            return scope;
        } catch (IOException e) {
            throw new UncheckedIOException("could not create the file for the stored series in " + directory, e);
        }
    }

    /** The scope open on this thread, or null. */
    public static SpillScope current() {
        return CURRENT.get();
    }

    /** Whether the series of this kind take no sample in this run. */
    boolean discards(Kind kind) {
        return discarded.contains(kind);
    }

    /** Bytes written so far (the size of the file). */
    public long bytes() {
        return end.get();
    }

    public Path file() {
        return file;
    }

    /** Appends {@code block}, from its position to its limit; returns where it starts in the file. */
    long write(ByteBuffer block) {
        long start = end.getAndAdd(block.remaining());
        long at = start;
        try {
            while (block.hasRemaining()) {
                at += channel.write(block, at);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("could not write the stored series to " + file
                    + " (is the disk full?)", e);
        }
        return start;
    }

    /** Fills {@code block}, from its position to its limit, with the bytes at {@code position}. */
    void read(ByteBuffer block, long position) {
        if (closed) {
            throw new IllegalStateException("the stored series of this run were already discarded: they are read"
                    + " before the scope is closed");
        }
        long at = position;
        try {
            while (block.hasRemaining()) {
                int n = channel.read(block, at);
                if (n < 0) {
                    throw new EOFException("block at " + position + " goes past the end of " + file);
                }
                at += n;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("could not read the stored series from " + file, e);
        }
    }

    /** Closes and deletes the file; the series it holds can no longer be read. */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (Thread.currentThread() == owner) {
            if (previous != null) {
                CURRENT.set(previous);
            } else {
                CURRENT.remove();
            }
        }
        try {
            channel.close();
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException("could not delete " + file, e);
        }
    }
}
