package org.od9.dsp;

import java.util.ArrayList;
import java.util.List;

/** Divides a target curve between the chip's tone controls and the software effect. */
final class Split {
    static final int N = 240;
    static final double F_LO = 20, F_HI = 20000;
    static final double BYPASS_DB = 0.5;
    static final double[] FREQ = new double[N];

    static {
        for (int i = 0; i < N; i++) {
            FREQ[i] = F_LO * Math.pow(F_HI / F_LO, i / (double) (N - 1));
        }
    }

    double fs;
    final ChipModel model;
    private final double[][] bass = new double[15][], treble = new double[15][];

    int bassPos, treblePos;
    double[] target = new double[N], chip = new double[N], residual = new double[N];
    double[] software = new double[N], heard = new double[N];
    double peak, rms;
    boolean active, eqActive, userEq;
    int capacity = 16;
    private List<Band> cal = new ArrayList<>();
    double[] calCurve = new double[N];
    double air, body, width = 1;
    List<Biquad> sections = new ArrayList<>();
    double preGainDb;

    Split(ChipModel model, double fs) {
        this.model = model;
        this.fs = fs;
        rebuild();
    }

    /** Air, Body and Stereo as factors (percent / 100); they take effect at the next apply. */
    void setEffects(double air, double body, double width) {
        this.air = air;
        this.body = body;
        this.width = width;
    }

    /** The cabin correction: software sections on top of the bands, outside the chip choice. */
    void setCalibration(List<Band> bands) {
        cal = bands;
        calCurve = curve(bands);
    }

    void setRate(double rate) {
        fs = rate;
        rebuild();
        calCurve = curve(cal);
    }

    void rebuild() {
        for (int p = -7; p <= 7; p++) {
            bass[p + 7] = curve(model.bassBand(p * ChipModel.STEP_DB));
            treble[p + 7] = curve(model.trebleBand(p * ChipModel.STEP_DB));
        }
    }

    double[] curve(Band b) {
        double[] c = new double[N];
        if (b.gain != 0) {
            Biquad q = b.biquad(fs);
            for (int i = 0; i < N; i++) {
                c[i] = q.db(FREQ[i], fs);
            }
        }
        return c;
    }

    double[] curve(List<Band> bands) {
        double[] c = new double[N];
        for (Band b : bands) {
            double[] one = curve(b);
            for (int i = 0; i < N; i++) {
                c[i] += one[i];
            }
        }
        return c;
    }

    /** Span of the remainder around 0 dB (the worst loss of resolution), and its RMS. */
    private double[] cost(double[] t, int b, int tr) {
        double hi = 0, lo = 0, sum = 0;
        double[] cb = bass[b + 7], ct = treble[tr + 7];
        for (int i = 0; i < N; i++) {
            double r = t[i] - cb[i] - ct[i];
            hi = Math.max(hi, r);
            lo = Math.min(lo, r);
            sum += r * r;
        }
        return new double[] {hi - lo, Math.sqrt(sum / N)};
    }

    /**
     * Picks the chip setting for the bands. With keep set, the current setting stays unless another
     * narrows the span by at least 1 dB, or keeps the span and lowers the RMS remainder by 0.5 dB.
     */
    void choose(List<Band> bands, int curBass, int curTreble, boolean keep) {
        double[] t = curve(bands);
        int bb = curBass, bt = curTreble;
        double[] best = null;
        for (int b = -7; b <= 7; b++) {
            for (int tr = -7; tr <= 7; tr++) {
                double[] c = cost(t, b, tr);
                if (best == null || c[0] < best[0] - 0.1
                        || (c[0] < best[0] + 0.1 && c[1] < best[1])) {
                    best = c;
                    bb = b;
                    bt = tr;
                }
            }
        }
        if (keep) {
            double[] cur = cost(t, curBass, curTreble);
            boolean better = cur[0] - best[0] >= 1.0
                    || (best[0] <= cur[0] + 0.1 && cur[1] - best[1] >= 0.5);
            if (!better) {
                bb = curBass;
                bt = curTreble;
            }
        }
        apply(bands, bb, bt);
    }

    /** Computes the software remainder for the bands on a given chip setting. */
    void apply(List<Band> bands, int b, int tr) {
        bassPos = b;
        treblePos = tr;
        target = curve(bands);
        peak = 0;
        double sum = 0, maxAbs = 0, maxUser = 0;
        for (int i = 0; i < N; i++) {
            chip[i] = bass[b + 7][i] + treble[tr + 7][i];
            double r = target[i] - chip[i];
            maxUser = Math.max(maxUser, Math.abs(r));
            r += calCurve[i];
            residual[i] = r;
            peak = Math.max(peak, r);
            maxAbs = Math.max(maxAbs, Math.abs(r));
            sum += r * r;
        }
        rms = Math.sqrt(sum / N);
        userEq = maxUser > BYPASS_DB;
        eqActive = maxAbs > BYPASS_DB;
        boolean filter = air != 0 || body != 0;
        double b0 = 1 + air + body, b1 = body - air;
        Biquad fir = filter ? Biquad.fir(b0, b1) : null;
        double total = 0;
        for (int i = 0; i < N; i++) {
            double fx = filter ? fir.db(FREQ[i], fs) : 0;
            software[i] = residual[i] + fx;
            heard[i] = target[i] + fx;
            total = Math.max(total, (eqActive ? residual[i] : 0) + fx);
        }
        if (filter) {
            // the section's extremes are at 0 Hz and at half the sample rate, outside the grid
            total = Math.max(total, (eqActive ? residual[0] : 0) + db(b0 + b1));
            total = Math.max(total, (eqActive ? residual[N - 1] : 0) + db(b0 - b1));
        }
        active = eqActive || filter || width != 1;
        sections = new ArrayList<>();
        preGainDb = 0;
        if (!active) {
            return;
        }
        preGainDb = (total > 0 ? -(total + 0.2) : 0) - db(Math.max(1, width));
        if (filter) {
            sections.add(fir);
        }
        if (!eqActive) {
            return;
        }
        boolean invBass = b != 0, invTreble = tr != 0;
        for (Band band : bands) {
            if (band.gain == 0) {
                continue;
            }
            if (model.matches(band)) {
                if (band.chip == Band.CHIP_BASS && invBass && band.gain == b * ChipModel.STEP_DB) {
                    invBass = false;
                    continue;
                }
                if (band.chip == Band.CHIP_TREBLE && invTreble
                        && band.gain == tr * ChipModel.STEP_DB) {
                    invTreble = false;
                    continue;
                }
            }
            sections.add(band.biquad(fs));
        }
        if (invBass) {
            sections.add(model.bassBand(-b * ChipModel.STEP_DB).biquad(fs));
        }
        if (invTreble) {
            sections.add(model.trebleBand(-tr * ChipModel.STEP_DB).biquad(fs));
        }
        for (Band band : cal) {
            if (sections.size() < capacity) {
                sections.add(band.biquad(fs));
            }
        }
    }

    private static double db(double gain) {
        return 20 * Math.log10(Math.max(Math.abs(gain), 1e-6));
    }
}
