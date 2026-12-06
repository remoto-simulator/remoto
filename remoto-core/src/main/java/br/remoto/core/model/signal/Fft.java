package br.remoto.core.model.signal;

/**
 * Iterative in-place radix-2 FFT. The result screen used it alone until the layered EMG noise
 * needed it in the core too; the twiddle factors come from {@link StrictMath}, so the output is the
 * same bit for bit on every architecture (MODEL-NOTES.md, section 1). The original screen used the
 * recursive FFT of Princeton, {@code br.remoto.util.FFT}.
 */
public final class Fft {

    private Fft() {
    }

    /**
     * Forward transform, in place, with no normalization.
     *
     * @param re real part
     * @param im imaginary part; both arrays have the same length, a power of 2
     */
    public static void transform(double[] re, double[] im) {
        int n = re.length;
        if (n != im.length || Integer.bitCount(n) != 1) {
            throw new IllegalArgumentException("length must be a power of 2: " + n);
        }
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) {
                j ^= bit;
            }
            j ^= bit;
            if (i < j) {
                double t = re[i];
                re[i] = re[j];
                re[j] = t;
                t = im[i];
                im[i] = im[j];
                im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double angle = -2 * Math.PI / len;
            double wRe = StrictMath.cos(angle);
            double wIm = StrictMath.sin(angle);
            for (int i = 0; i < n; i += len) {
                double curRe = 1;
                double curIm = 0;
                for (int k = 0; k < len / 2; k++) {
                    int a = i + k;
                    int b = a + len / 2;
                    double tRe = re[b] * curRe - im[b] * curIm;
                    double tIm = re[b] * curIm + im[b] * curRe;
                    re[b] = re[a] - tRe;
                    im[b] = im[a] - tIm;
                    re[a] += tRe;
                    im[a] += tIm;
                    double next = curRe * wRe - curIm * wIm;
                    curIm = curRe * wIm + curIm * wRe;
                    curRe = next;
                }
            }
        }
    }

    /** Inverse transform, in place, divided by the length: {@code inverse(transform(x)) == x}. */
    public static void inverse(double[] re, double[] im) {
        int n = re.length;
        for (int i = 0; i < im.length; i++) {
            im[i] = -im[i];
        }
        transform(re, im);
        for (int i = 0; i < n; i++) {
            re[i] /= n;
            im[i] = -im[i] / n;
        }
    }

    /** The smallest power of 2 that is at least {@code n} (and at least 2). */
    public static int size(int n) {
        int m = Integer.highestOneBit(Math.max(2, n));
        return m < n ? m << 1 : m;
    }
}
