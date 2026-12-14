package org.od9.dsp;

import java.io.IOException;
import java.util.Locale;

/** Left against right speaker phase from bass level: test signals, the run and its verdicts. */
final class PhaseAnalysis {
    static final int FS = 48000;
    /** What a slot of a take plays. */
    static final int SIL = 0, SUM = 1, DIFF = 2, LEFT = 3, RIGHT = 4;
    /** Fader positions; TILT is centre moved TILT_STEPS towards the rear. */
    static final int FRONT = 0, REAR = 1, CENTRE = 2, TILT = 3, TILT_STEPS = 6;
    static final int FL = 0, FR = 1, RL = 2, RR = 3, SUB = 4;
    /** A speaker's verdict; IN and OUT are against the other speaker of its pair. */
    static final int IN = 0, OUT = 1, NONE = 2, UNCLEAR = 3, OFF = 4, HEARD = 5, ALONE = 6,
            REWIRE = 7;
    static final int OK = 0, FILTER = 1, WIRING = 2, STOPPED = 3;

    static final double F1 = 50, F2 = 120, LEVEL = 0.25;
    static final double PRESENT_DB = 10, PAIR_DB = 3, SUB_FLOOR_DB = -20, SUM_FEED_DB = 10;
    private static final int SWEEP = FS * 6 / 10, LEAD = FS * 6 / 10, TAIL = FS * 8 / 10;
    private static final int SLOT = FS * 11 / 10, SLOT_SUB = FS * 18 / 10;
    private static final int W_PRE = FS / 50, W_POST = FS * 15 / 100;
    // the built-in microphone can start recording after playback has begun
    private static final int D_MIN = W_PRE - LEAD, D_MAX = FS * 6 / 10, D_STEP = FS / 1000;

    /** Plays and records a take; the subwoofer output goes on at sample switchAt when that is >= 0. */
    interface Rig {
        double[] record(int fade, short[] stereo, int frames, int switchAt, int speakers)
                throws IOException, InterruptedException;
    }

    static final class Result {
        final int[] verdict = {NONE, NONE, NONE, NONE, OFF};
        int kind = STOPPED;
        /** Channels the filter inverts, as a bit mask (bit 0 = left). */
        int invert;
        /** True when the filter setting also holds with the subwoofer output on. */
        boolean subOk;
        String text = "";
    }

    private static double[] template;

    private PhaseAnalysis() {
    }

    private static synchronized double[] template() {
        if (template == null) {
            double[] s = new double[SWEEP];
            double t1 = SWEEP / (double) FS, k = Math.log(F2 / F1);
            for (int i = 0; i < SWEEP; i++) {
                double t = i / (double) FS;
                double env = Math.min(1, Math.min(i / 960.0, (SWEEP - i) / 960.0));
                s[i] = env * Math.sin(2 * Math.PI * F1 * t1 / k * (Math.exp(t * k / t1) - 1));
            }
            template = s;
        }
        return template;
    }

    static int frames(int slots, boolean sub) {
        return LEAD + slots * (sub ? SLOT_SUB : SLOT) + TAIL;
    }

    /** Recorded sample at which the output is switched, between the two slots of a subwoofer take. */
    static int switchAt() {
        return LEAD + SWEEP + (SLOT_SUB - SWEEP) * 5 / 8;
    }

    /** Interleaved stereo signal of a take: one sweep per slot on the channels its kind names. */
    static short[] signal(int[] slots, boolean sub) {
        double[] t = template();
        short[] pcm = new short[2 * frames(slots.length, sub)];
        for (int k = 0; k < slots.length; k++) {
            int at = LEAD + k * (sub ? SLOT_SUB : SLOT), kind = slots[k];
            for (int i = 0; kind != SIL && i < SWEEP; i++) {
                short v = (short) Math.round(LEVEL * t[i] * 32767);
                pcm[2 * (at + i)] = kind == RIGHT ? 0 : v;
                pcm[2 * (at + i) + 1] = kind == LEFT ? 0 : kind == DIFF ? (short) -v : v;
            }
        }
        return pcm;
    }

    /**
     * The recording passed through the sweep's matched filter, cut into one window per slot. The
     * playback delay is the one that puts the most energy into the windows of the sounding slots.
     */
    static double[][] windows(double[] rec, int[] slots, boolean sub) {
        int n = 1;
        while (n < rec.length + SWEEP) {
            n <<= 1;
        }
        double[] re = new double[n], im = new double[n], tr = new double[n], ti = new double[n];
        System.arraycopy(rec, 0, re, 0, rec.length);
        System.arraycopy(template(), 0, tr, 0, SWEEP);
        Fft.transform(re, im);
        Fft.transform(tr, ti);
        for (int i = 0; i < n; i++) {
            double r = re[i] * tr[i] + im[i] * ti[i], x = im[i] * tr[i] - re[i] * ti[i];
            re[i] = r;
            im[i] = -x;
        }
        Fft.transform(re, im);
        double[] cum = new double[rec.length + 1];
        for (int i = 0; i < rec.length; i++) {
            cum[i + 1] = cum[i] + re[i] * re[i];
        }
        int step = sub ? SLOT_SUB : SLOT, best = D_MIN;
        double most = -1;
        for (int d = D_MIN; d <= D_MAX; d += D_STEP) {
            double e = 0;
            for (int k = 0; k < slots.length; k++) {
                if (slots[k] != SIL) {
                    int at = LEAD + k * step + d;
                    e += cum[Math.min(rec.length, at + W_POST)] - cum[Math.max(0, at - W_PRE)];
                }
            }
            if (e > most) {
                most = e;
                best = d;
            }
        }
        double[][] w = new double[slots.length][W_PRE + W_POST];
        for (int k = 0; k < slots.length; k++) {
            int at = LEAD + k * step + best - W_PRE;
            for (int i = 0; i < w[k].length; i++) {
                w[k][i] = at + i < rec.length ? re[at + i] / n : 0;
            }
        }
        return w;
    }

    static double energy(double[] w) {
        double e = 0;
        for (double v : w) {
            e += v * v;
        }
        return e;
    }

    private static double db(double ratio) {
        return 10 * Math.log10(Math.max(ratio, 1e-30));
    }

    private static boolean heard(double e, double noise) {
        return db(e / Math.max(noise, 1e-30)) >= PRESENT_DB;
    }

    private static double[] energies(Rig rig, int fade, int speakers, int... kinds)
            throws IOException, InterruptedException {
        int[] slots = new int[kinds.length + 1];
        System.arraycopy(kinds, 0, slots, 1, kinds.length);
        double[][] w = windows(rig.record(fade, signal(slots, false), frames(slots.length, false),
                -1, speakers), slots, false);
        double[] e = new double[slots.length];
        for (int k = 0; k < e.length; k++) {
            e[k] = energy(w[k]);
        }
        return e;
    }

    /** Energy the subwoofer output adds to a slot kind: two slots, the output switched between. */
    private static double subAlone(Rig rig, int kind, int speakers)
            throws IOException, InterruptedException {
        int[] slots = {kind, kind};
        double[][] w = windows(rig.record(CENTRE, signal(slots, true), frames(2, true),
                switchAt(), speakers | 1 << SUB), slots, true);
        double s = 0;
        for (int i = 0; i < w[0].length; i++) {
            s += (w[1][i] - w[0][i]) * (w[1][i] - w[0][i]);
        }
        return s;
    }

    /**
     * The speaker of the end's pair taken as the reversed one: the side whose front and rear add
     * up least against their energies added. Either choice brings the pair into phase.
     */
    private static int reversed(Rig rig, int end) throws IOException, InterruptedException {
        double[] f = energies(rig, FRONT, 3, LEFT, RIGHT), b = energies(rig, REAR, 12, LEFT, RIGHT);
        double[] t = energies(rig, TILT, 15, LEFT, RIGHT);
        double a = Math.pow(10, -TILT_STEPS * 1.25 / 10);
        double left = t[1] / (a * f[1] + b[1]), right = t[2] / (a * f[2] + b[2]);
        return 2 * end + (left < right ? 0 : 1);
    }

    /** The whole check. subOn tells whether the subwoofer output was on before the run. */
    static Result run(Rig rig, boolean subOn) throws IOException, InterruptedException {
        Result r = new Result();
        int[] rel = new int[2];
        boolean unclear = false, any = false;
        double gain = 0, noise = Double.MAX_VALUE;
        int speakers = 0;
        for (int end = FRONT; end <= REAR; end++) {
            int l = 2 * end, rt = l + 1;
            double[] e = energies(rig, end, 3 << l, SUM, DIFF);
            noise = Math.min(noise, e[0]);
            if (!heard(Math.max(e[1], e[2]), e[0])) {
                continue;
            }
            any = true;
            double d = db(e[1] / e[2]);
            if (Math.abs(d) >= PAIR_DB) {
                rel[end] = d > 0 ? 1 : -1;
                r.verdict[l] = r.verdict[rt] = d > 0 ? IN : OUT;
                gain = gain == 0 ? Math.abs(d) : Math.min(gain, Math.abs(d));
                speakers |= 3 << l;
                continue;
            }
            e = energies(rig, end, 3 << l, LEFT, RIGHT);
            boolean left = heard(e[1], e[0]), right = heard(e[2], e[0]);
            r.verdict[l] = left ? (right ? UNCLEAR : ALONE) : NONE;
            r.verdict[rt] = right ? (left ? UNCLEAR : ALONE) : NONE;
            unclear |= left && right;
            speakers |= (left ? 1 : 0) << l | (right ? 2 : 0) << l;
        }
        if (!any) {
            r.text = "Raise the volume and check again.";
            return r;
        }
        if (unclear) {
            r.text = "Keep the cabin quiet, raise the volume and check again.";
            return r;
        }
        if (rel[FRONT] * rel[REAR] < 0) {
            int end = rel[FRONT] < 0 ? FRONT : REAR;
            r.kind = WIRING;
            r.verdict[reversed(rig, end)] = REWIRE;
            r.text = "Swap the wires of the speaker marked red.";
            return r;
        }
        if (rel[FRONT] + rel[REAR] >= 0) {
            r.kind = OK;
            r.subOk = true;
            r.text = rel[FRONT] + rel[REAR] == 0 ? "Connect a left and right pair to compare."
                    : "Leave the wiring as it is.";
            return r;
        }
        if (subOn) {
            // a subwoofer fed with left plus right falls silent when one channel is inverted
            double sum = subAlone(rig, SUM, speakers);
            if (heard(sum, 2 * noise)) {
                r.verdict[SUB] = HEARD;
                if (db(sum / subAlone(rig, DIFF, speakers)) >= SUM_FEED_DB) {
                    r.kind = WIRING;
                    for (int i = FR; i <= RR; i += 2) {
                        if ((speakers >> i & 1) == 1) {
                            r.verdict[i] = REWIRE;
                        }
                    }
                    r.text = "Swap the wires of the speakers marked red.";
                    return r;
                }
            } else {
                r.verdict[SUB] = NONE;
            }
            r.subOk = true;
        }
        r.kind = FILTER;
        r.invert = 1;
        r.text = String.format(Locale.US, "Keep the correction on: bass is %.0f dB louder "
                + "with it.", gain);
        return r;
    }
}
