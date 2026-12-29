package br.remoto.core.simulation.util;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Rows of two {@code double} (and, if keyed, an {@code int} key), appended one at a time and read
 * by index: the storage under {@link DoubleSeries} and {@link SignalLog}.
 *
 * <p>Rows go into blocks of {@link #BLOCK} rows, in primitive arrays. A full block goes to the
 * file of the {@link SpillScope} that was open on the thread that created the rows, if there was
 * one, and its arrays are reused; with no scope, the full block is kept in memory. Only the block
 * being filled and the last block read are in memory, whatever the duration of the run.
 *
 * <p>A block is written as columns (keys, then the first values, then the second), each value as
 * the eight bytes of its {@code double}: what is read back is bit for bit what was appended,
 * including the {@code NaN} of a proprioceptor that is not integrated.
 *
 * <p>Appending is done by one thread at a time (the one that updates the element the rows belong
 * to); reading is done after the run, on the thread that writes the results.
 */
final class SampleRows {

    /** Rows per block: 4096 rows are 64 KB of values, 80 KB with keys. */
    static final int BLOCK = 4096;

    private final boolean keyed;
    private final SpillScope spill;

    /** Whether the run does not save these rows: nothing is appended, and there are none to read. */
    private final boolean discarded;

    // the block being filled
    private int[] keys;
    private double[] first;
    private double[] second;
    private int filled;

    // the full blocks: in memory, or the position of each in the file
    private final List<int[]> keyBlocks;
    private final List<double[]> firstBlocks;
    private final List<double[]> secondBlocks;
    private long[] positions = new long[0];
    private int blocks;

    // the last block read from the file
    private int cached = -1;
    private int[] cachedKeys;
    private double[] cachedFirst;
    private double[] cachedSecond;
    private ByteBuffer io;

    SampleRows(boolean keyed, SpillScope.Kind kind) {
        this.keyed = keyed;
        this.spill = SpillScope.current();
        this.discarded = spill != null && spill.discards(kind);
        boolean memory = spill == null;
        keyBlocks = memory && keyed ? new ArrayList<>() : null;
        firstBlocks = memory ? new ArrayList<>() : null;
        secondBlocks = memory ? new ArrayList<>() : null;
        newBlock();
    }

    /** Whether the full blocks go to a file. */
    boolean spills() {
        return spill != null;
    }

    int size() {
        return blocks * BLOCK + filled;
    }

    void add(int key, double a, double b) {
        if (discarded) {
            return;
        }
        if (filled == BLOCK) {
            seal();
        }
        if (keyed) {
            keys[filled] = key;
        }
        first[filled] = a;
        second[filled] = b;
        filled++;
    }

    int key(int row) {
        check(row);
        int b = row / BLOCK;
        int i = row % BLOCK;
        if (b == blocks) {
            return keys[i];
        }
        return spill == null ? keyBlocks.get(b)[i] : load(b).cachedKeys[i];
    }

    double first(int row) {
        check(row);
        int b = row / BLOCK;
        int i = row % BLOCK;
        if (b == blocks) {
            return first[i];
        }
        return spill == null ? firstBlocks.get(b)[i] : load(b).cachedFirst[i];
    }

    double second(int row) {
        check(row);
        int b = row / BLOCK;
        int i = row % BLOCK;
        if (b == blocks) {
            return second[i];
        }
        return spill == null ? secondBlocks.get(b)[i] : load(b).cachedSecond[i];
    }

    /** The first values of every row, in one array (the second with {@code second = true}). */
    double[] column(boolean secondColumn) {
        double[] out = new double[size()];
        for (int b = 0; b < blocks; b++) {
            double[] block = spill == null ? (secondColumn ? secondBlocks : firstBlocks).get(b)
                    : (secondColumn ? load(b).cachedSecond : load(b).cachedFirst);
            System.arraycopy(block, 0, out, b * BLOCK, BLOCK);
        }
        System.arraycopy(secondColumn ? second : first, 0, out, blocks * BLOCK, filled);
        return out;
    }

    void clear() {
        blocks = 0;
        filled = 0;
        cached = -1;
        if (spill == null) {
            if (keyBlocks != null) {
                keyBlocks.clear();
            }
            firstBlocks.clear();
            secondBlocks.clear();
        }
    }

    private void check(int row) {
        if (row < 0 || row >= size()) {
            throw new IndexOutOfBoundsException("row " + row + " of " + size());
        }
    }

    private void newBlock() {
        keys = keyed ? new int[BLOCK] : null;
        first = new double[BLOCK];
        second = new double[BLOCK];
    }

    /** The block being filled is full: to the file, or kept in memory. */
    private void seal() {
        if (spill == null) {
            if (keyed) {
                keyBlocks.add(keys);
            }
            firstBlocks.add(first);
            secondBlocks.add(second);
            newBlock();
        } else {
            ByteBuffer buffer = buffer();
            buffer.clear();
            if (keyed) {
                buffer.asIntBuffer().put(keys);
                buffer.position(BLOCK * Integer.BYTES);
            }
            int at = buffer.position();
            buffer.asDoubleBuffer().put(first);
            buffer.position(at + BLOCK * Double.BYTES);
            buffer.asDoubleBuffer().put(second);
            buffer.position(at + 2 * BLOCK * Double.BYTES);
            buffer.flip();
            if (blocks == positions.length) {
                positions = Arrays.copyOf(positions, Math.max(8, blocks * 2));
            }
            positions[blocks] = spill.write(buffer);
        }
        blocks++;
        filled = 0;
    }

    private SampleRows load(int block) {
        if (cached == block) {
            return this;
        }
        if (cachedFirst == null) {
            cachedKeys = keyed ? new int[BLOCK] : null;
            cachedFirst = new double[BLOCK];
            cachedSecond = new double[BLOCK];
        }
        ByteBuffer buffer = buffer();
        buffer.clear();
        spill.read(buffer, positions[block]);
        buffer.flip();
        if (keyed) {
            buffer.asIntBuffer().get(cachedKeys);
            buffer.position(BLOCK * Integer.BYTES);
        }
        int at = buffer.position();
        buffer.asDoubleBuffer().get(cachedFirst);
        buffer.position(at + BLOCK * Double.BYTES);
        buffer.asDoubleBuffer().get(cachedSecond);
        cached = block;
        return this;
    }

    private ByteBuffer buffer() {
        if (io == null) {
            int bytes = BLOCK * (2 * Double.BYTES + (keyed ? Integer.BYTES : 0));
            io = ByteBuffer.allocate(bytes).order(ByteOrder.nativeOrder());
        }
        return io;
    }
}
