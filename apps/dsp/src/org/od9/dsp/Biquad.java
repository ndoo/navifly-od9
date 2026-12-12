package org.od9.dsp;

final class Biquad {
    static final int PEAK = 0, LOW_SHELF = 1, HIGH_SHELF = 2;

    final double b0, b1, b2, a1, a2;

    private Biquad(double b0, double b1) {
        this.b0 = b0;
        this.b1 = b1;
        b2 = 0;
        a1 = 0;
        a2 = 0;
    }

    /** Two-tap section y = b0 x + b1 x_prev. */
    static Biquad fir(double b0, double b1) {
        return new Biquad(b0, b1);
    }

    Biquad(int type, double f, double gainDb, double q, double fs) {
        double a = Math.pow(10, gainDb / 40);
        double w = 2 * Math.PI * Math.min(f, fs * 0.45) / fs;
        double cs = Math.cos(w), alpha = Math.sin(w) / (2 * q);
        double n0, n1, n2, d0, d1, d2;
        if (type == PEAK) {
            n0 = 1 + alpha * a;
            n1 = -2 * cs;
            n2 = 1 - alpha * a;
            d0 = 1 + alpha / a;
            d1 = -2 * cs;
            d2 = 1 - alpha / a;
        } else {
            double s = type == LOW_SHELF ? 1 : -1;
            double r = 2 * Math.sqrt(a) * alpha;
            n0 = a * ((a + 1) - s * (a - 1) * cs + r);
            n1 = s * 2 * a * ((a - 1) - s * (a + 1) * cs);
            n2 = a * ((a + 1) - s * (a - 1) * cs - r);
            d0 = (a + 1) + s * (a - 1) * cs + r;
            d1 = -s * 2 * ((a - 1) + s * (a + 1) * cs);
            d2 = (a + 1) + s * (a - 1) * cs - r;
        }
        b0 = n0 / d0;
        b1 = n1 / d0;
        b2 = n2 / d0;
        a1 = d1 / d0;
        a2 = d2 / d0;
    }

    double db(double f, double fs) {
        double w = 2 * Math.PI * f / fs;
        double c1 = Math.cos(w), c2 = Math.cos(2 * w);
        double num = b0 * b0 + b1 * b1 + b2 * b2 + 2 * (b0 * b1 + b1 * b2) * c1 + 2 * b0 * b2 * c2;
        double den = 1 + a1 * a1 + a2 * a2 + 2 * (a1 + a1 * a2) * c1 + 2 * a2 * c2;
        return 10 * Math.log10(Math.max(num / den, 1e-12));
    }
}
