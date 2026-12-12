package org.od9.dsp;

/** Sweep signal and the analysis of a recording of it, on the Split frequency grid. */
final class Measure {
    static final int FS = 48000, N = 1 << 18;
    static final double BOOST_DB = 3, CUT_DB = 12, MIC_CAP_DB = 20;
    private static final double T = 4.0, PRE = 0.3, F1 = 15, F2 = 22000, LEVEL = 0.25;
    private static final double NARROW_OCT = 1 / 3.0;

    private static double[] signal;
    private static double[] signalPower;

    private Measure() {
    }

    static synchronized double[] signal() {
        if (signal == null) {
            double[] s = new double[N];
            int start = (int) (PRE * FS), len = (int) (T * FS);
            double k = Math.log(F2 / F1);
            for (int i = 0; i < len; i++) {
                double t = i / (double) FS;
                double ph = 2 * Math.PI * F1 * T / k * (Math.exp(t * k / T) - 1);
                double env = Math.min(1, Math.min(i / 960.0, (len - i) / 240.0));
                s[start + i] = LEVEL * env * Math.sin(ph);
            }
            signalPower = Fft.power(s);
            signal = s;
        }
        return signal;
    }

    private static double lerp(double f, double f0, double f1, double a, double b) {
        return a + (b - a) * Math.log(f / f0) / Math.log(f1 / f0);
    }

    /** Width of the averaging window in octaves: a single mic position is unreliable in the treble. */
    static double smoothingOctaves(double f) {
        if (f <= 200) {
            return 1 / 6.0;
        }
        if (f < 500) {
            return lerp(f, 200, 500, 1 / 6.0, 1 / 3.0);
        }
        if (f <= 2000) {
            return 1 / 3.0;
        }
        if (f < 4000) {
            return lerp(f, 2000, 4000, 1 / 3.0, 1);
        }
        return 1;
    }

    /** Recording over sweep in dB at each grid frequency. */
    static double[] response(double[] samples) {
        signal();
        double[] p = Fft.power(samples);
        double[] d = new double[Split.N];
        for (int i = 0; i < Split.N; i++) {
            double half = Math.pow(2, smoothingOctaves(Split.FREQ[i]) / 2);
            int lo = Math.max(1, (int) Math.floor(Split.FREQ[i] / half * N / FS));
            int hi = Math.min(p.length - 1, (int) Math.ceil(Split.FREQ[i] * half * N / FS));
            double num = 0, den = 0;
            for (int k = lo; k <= hi; k++) {
                num += p[k];
                den += signalPower[k];
            }
            d[i] = 10 * Math.log10(Math.max(num, 1e-30) / Math.max(den, 1e-30));
        }
        return d;
    }

    static double mean(double[] d, boolean[] ok, double lo, double hi) {
        double s = 0;
        int n = 0;
        for (int i = 0; i < Split.N; i++) {
            if (Split.FREQ[i] >= lo && Split.FREQ[i] <= hi && (ok == null || ok[i])) {
                s += d[i];
                n++;
            }
        }
        return n == 0 ? Double.NaN : s / n;
    }

    /** A cabin response relative to its 300 Hz–3 kHz level, with the frequencies that can be trusted. */
    static final class Cabin {
        final double[] rel = new double[Split.N];
        final boolean[] ok = new boolean[Split.N];
    }

    /** Null when the sweep is less than 20 dB above the noise between 200 Hz and 5 kHz. */
    static Cabin cabin(double[] meas, double[] noise, MicCal mic) {
        if (!(mean(meas, null, 200, 5000) - mean(noise, null, 200, 5000) >= 20)) {
            return null;
        }
        Cabin c = new Cabin();
        for (int i = 0; i < Split.N; i++) {
            c.ok[i] = meas[i] - noise[i] >= 10;
            c.rel[i] = meas[i];
            if (mic != null) {
                double m = mic.at(Split.FREQ[i]);
                c.rel[i] -= Math.max(m, -MIC_CAP_DB);
                c.ok[i] &= m >= -MIC_CAP_DB;
            }
        }
        double ref = mean(c.rel, c.ok, 300, 3000);
        if (Double.isNaN(ref)) {
            return null;
        }
        for (int i = 0; i < Split.N; i++) {
            c.rel[i] -= ref;
        }
        return c;
    }

    /**
     * Correction towards the target: a fraction of the deviation, cuts to CUT_DB, boosts to BOOST_DB
     * and none for a dip narrower than a third of an octave.
     */
    static double[] correction(Cabin c, double[] target) {
        double[] d = new double[Split.N];
        for (int i = 0; i < Split.N; i++) {
            d[i] = c.ok[i] ? target[i] - c.rel[i] : 0;
        }
        for (int i = 0; i < Split.N; i++) {
            if (d[i] <= 0) {
                continue;
            }
            int j = i;
            while (j + 1 < Split.N && d[j + 1] > 0) {
                j++;
            }
            if (Math.log(Split.FREQ[j] / Split.FREQ[i]) / Math.log(2) < NARROW_OCT) {
                for (int k = i; k <= j; k++) {
                    d[k] = 0;
                }
            }
            i = j;
        }
        for (int i = 0; i < Split.N; i++) {
            d[i] = Math.max(-CUT_DB, Math.min(BOOST_DB, d[i]));
        }
        return d;
    }

    static double[] weight(Cabin c) {
        double[] w = new double[Split.N];
        for (int i = 0; i < Split.N; i++) {
            w[i] = c.ok[i] ? 1 : 0.1;
        }
        return w;
    }
}
