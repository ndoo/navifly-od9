package org.od9.dsp;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Fits a band list to a correction curve given on the Split grid. */
final class BandFit {
    private static final double[] QS = {0.5, 0.6, 0.7, 0.85, 1.0, 1.2, 1.4, 1.7, 2.0, 2.5, 3.0, 3.6,
            4.3, 5.0, 6.0};
    private static final double BAND_LIMIT = 12, F_STEP = Math.pow(2, 1 / 24.0);
    private static final double PICK_DB = 0.25, KEEP_DB = 0.15;
    private static final double[] GAIN_STEPS = {0, -0.5, 0.5, -0.2, 0.2, -0.1, 0.1};
    private static final int ROUNDS = 8;
    /** Raised when the fit changes, so that a stored measurement is fitted again. */
    static final int VERSION = 3;

    private BandFit() {
    }

    /** The correction curve is smoothed more widely as frequency rises; the bands may follow it. */
    static double maxQ(double f) {
        return f < 500 ? 6.0 : f < 2000 ? 4.3 : 3.0;
    }

    private static double cost(double[] err, double[] w, double[] c) {
        double s = 0;
        for (int i = 0; i < err.length; i++) {
            double d = err[i] - c[i];
            s += w[i] * d * d;
        }
        return s;
    }

    private static Band bestGain(Split s, double[] err, double[] w, Band shape, double lim) {
        Band best = null;
        double bestCost = cost(err, w, new double[err.length]);
        for (double g = -lim; g <= lim; g += 0.5) {
            if (g == 0) {
                continue;
            }
            Band b = shape.copy();
            b.gain = g;
            double c = cost(err, w, s.curve(b));
            if (c < bestCost) {
                bestCost = c;
                best = b;
            }
        }
        return best;
    }

    private static void add(double[] err, double[] c, double sign) {
        for (int i = 0; i < err.length; i++) {
            err[i] += sign * c[i];
        }
    }

    private static void take(Split s, double[] err, Band b, List<Band> out) {
        add(err, s.curve(b), -1);
        out.add(b);
    }

    /** Peaking bands at the largest remaining error, then refine(). */
    static List<Band> fit(Split s, double[] correction, double[] weight, int maxBands) {
        double[] err = correction.clone();
        List<Band> out = new ArrayList<>();
        while (out.size() < maxBands) {
            int at = -1;
            double worst = PICK_DB;
            for (int i = 0; i < Split.N; i++) {
                double e = Math.abs(err[i]) * Math.sqrt(weight[i]);
                if (Split.FREQ[i] >= 30 && Split.FREQ[i] <= 16000 && e > worst) {
                    worst = e;
                    at = i;
                }
            }
            if (at < 0) {
                break;
            }
            double f = Math.rint(Split.FREQ[at]);
            Band best = null;
            double bestCost = Double.MAX_VALUE;
            for (double q : QS) {
                if (q > maxQ(f)) {
                    break;
                }
                Band cand = bestGain(s, err, weight, new Band(Biquad.PEAK, f, 1, q, Band.NONE),
                        BAND_LIMIT);
                if (cand != null) {
                    double c = cost(err, weight, s.curve(cand));
                    if (c < bestCost) {
                        bestCost = c;
                        best = cand;
                    }
                }
            }
            if (best == null) {
                break;
            }
            take(s, err, best, out);
        }
        refine(s, err, weight, out);
        return out;
    }

    /** The Q values next to q in the list, up to the limit. */
    private static double[] near(double q, double limit) {
        int at = 0;
        for (int i = 0; i < QS.length; i++) {
            if (QS[i] <= limit && Math.abs(QS[i] - q) < Math.abs(QS[at] - q)) {
                at = i;
            }
        }
        double lo = QS[Math.max(0, at - 1)], hi = QS[Math.min(QS.length - 1, at + 1)];
        return hi <= limit ? new double[] {QS[at], lo, hi} : new double[] {QS[at], lo};
    }

    /** Coordinate descent over all bands together: each in turn moves in gain, frequency and Q. */
    private static void refine(Split s, double[] err, double[] w, List<Band> bands) {
        for (int round = 0; round < ROUNDS; round++) {
            boolean moved = false;
            for (int k = 0; k < bands.size(); k++) {
                Band cur = bands.get(k);
                double[] curCurve = s.curve(cur);
                add(err, curCurve, 1);
                Band best = cur;
                double bestCost = cost(err, w, curCurve);
                for (double f : new double[] {cur.f, cur.f / F_STEP, cur.f * F_STEP}) {
                    if (f < 30 || f > 16000) {
                        continue;
                    }
                    for (double q : near(cur.q, maxQ(f))) {
                        for (double dg : GAIN_STEPS) {
                            Band c = cur.copy();
                            c.f = Math.rint(f * 10) / 10;
                            c.q = q;
                            c.gain = Math.rint(10 * Math.max(-BAND_LIMIT,
                                    Math.min(BAND_LIMIT, cur.gain + dg))) / 10;
                            double cc = cost(err, w, s.curve(c));
                            if (cc < bestCost - 1e-9) {
                                bestCost = cc;
                                best = c;
                            }
                        }
                    }
                }
                moved |= best != cur;
                bands.set(k, best);
                add(err, s.curve(best), -1);
            }
            if (!moved) {
                break;
            }
        }
        for (Iterator<Band> it = bands.iterator(); it.hasNext();) {
            Band b = it.next();
            if (Math.abs(b.gain) < KEEP_DB) {
                add(err, s.curve(b), 1);
                it.remove();
            }
        }
    }
}
