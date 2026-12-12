package org.od9.dsp;

import java.util.Arrays;

/** Band placement: the regular spacing for a number of bands, and the widest gap between bands. */
final class BandLayout {
    static final double F_LO = 20, F_HI = 20000;
    private static final double Q_MIN = 0.7, Q_MAX = 4.3;
    private static final double[] ISO = {20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315,
            400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000,
            12500, 16000, 20000};
    private static final int I_31 = 2, I_63 = 5, I_100 = 7, I_1K = 17, I_10K = 27, I_16K = 29;

    private BandLayout() {
    }

    /** The third-octave centre frequency nearest to f on a log scale. */
    static double iso(double f) {
        double best = ISO[0];
        for (double c : ISO) {
            if (Math.abs(Math.log(c / f)) < Math.abs(Math.log(best / f))) {
                best = c;
            }
        }
        return best;
    }

    /**
     * Frequencies for n bands, ascending: evenly spaced on a log scale between 63 Hz and 16 kHz
     * (100 Hz and 10 kHz up to three bands, 31.5 Hz and 16 kHz from ten), each on a third-octave
     * centre. One band sits at 1 kHz.
     */
    static double[] grid(int n) {
        if (n <= 0) {
            return new double[0];
        }
        if (n == 1) {
            return new double[] {ISO[I_1K]};
        }
        int lo = n <= 3 ? I_100 : n <= 9 ? I_63 : I_31;
        int hi = n <= 3 ? I_10K : I_16K;
        if (n > hi - lo + 1) {
            lo = 0;
            hi = ISO.length - 1;
        }
        double[] g = new double[n];
        for (int i = 0; i < n; i++) {
            g[i] = ISO[(int) Math.rint(lo + i * (hi - lo) / (double) (n - 1))];
        }
        return g;
    }

    /** Q of a peaking band whose bandwidth is the given number of octaves. */
    static double qForOctaves(double octaves) {
        double r = Math.pow(2, octaves);
        double q = Math.sqrt(r) / (r - 1);
        return Math.rint(Math.max(Q_MIN, Math.min(Q_MAX, q)) * 100) / 100;
    }

    /** Q that makes neighbouring bands of grid(n) meet. */
    static double gridQ(int n) {
        if (n < 2) {
            return 1.0;
        }
        double[] g = grid(n);
        return qForOctaves(Math.log(g[n - 1] / g[0]) / Math.log(2) / (n - 1));
    }

    /**
     * Frequencies for nFree movable bands, ascending, beside bands fixed at the given frequencies:
     * the grid for all of them, where each fixed band takes the slot nearest to it and the movable
     * bands get the rest.
     */
    static double[] spread(double[] fixed, int nFree) {
        double[] g = grid(fixed.length + nFree);
        boolean[] taken = new boolean[g.length];
        for (double f : fixed) {
            int best = -1;
            for (int i = 0; i < g.length; i++) {
                if (!taken[i] && (best < 0
                        || Math.abs(Math.log(g[i] / f)) < Math.abs(Math.log(g[best] / f)))) {
                    best = i;
                }
            }
            taken[best] = true;
        }
        double[] out = new double[nFree];
        int k = 0;
        for (int i = 0; i < g.length && k < nFree; i++) {
            if (!taken[i]) {
                out[k++] = g[i];
            }
        }
        return out;
    }

    /**
     * Place for one more band among bands at the given frequencies: the log centre of the widest
     * gap, counting the gaps to the 20 Hz and 20 kHz ends, on a third-octave centre when one lies
     * inside the gap. Of equal gaps the lowest wins. Returns {frequency, Q}; the Q spans half the gap.
     */
    static double[] gap(double[] freqs) {
        double[] f = new double[freqs.length + 2];
        f[0] = F_LO;
        f[1] = F_HI;
        for (int i = 0; i < freqs.length; i++) {
            f[i + 2] = Math.max(F_LO, Math.min(F_HI, freqs[i]));
        }
        Arrays.sort(f);
        int at = 0;
        double widest = -1;
        for (int i = 0; i + 1 < f.length; i++) {
            double w = Math.log(f[i + 1] / f[i]);
            if (w > widest + 1e-9) {
                widest = w;
                at = i;
            }
        }
        double a = f[at], b = f[at + 1];
        double centre = Math.sqrt(a * b), snapped = iso(centre);
        double place = snapped > a && snapped < b ? snapped : Math.rint(centre);
        return new double[] {place, qForOctaves(widest / Math.log(2) / 2)};
    }
}
