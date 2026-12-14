package org.od9.dsp;

import java.util.Random;

/** Speaker phase check against a simulated car; run from HostTest. */
final class PhaseTest {
    private static int failed;

    private PhaseTest() {
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (!ok) {
            failed++;
        }
    }

    /** Speakers with a polarity, a level and a distance, a reflection each, and microphone noise. */
    private static final class Car implements PhaseAnalysis.Rig {
        final double[] gain = {1, 0.8, 0.5, 0.6, 0};
        final int[] pol = {1, 1, 1, 1, 1};
        final int[] delay = {110, 150, 380, 420, 300};
        int latency = 6000, takes;
        double noise = 0.0005;
        private final Random rnd = new Random(1);

        Car speakers(String wired) {
            for (int i = 0; i < 5; i++) {
                char c = wired.charAt(i);
                gain[i] = c == '.' ? 0 : gain[i] == 0 ? 0.7 : gain[i];
                pol[i] = c == '-' ? -1 : 1;
            }
            return this;
        }

        @Override
        public double[] record(int fade, short[] stereo, int frames, int switchAt, int speakers) {
            takes++;
            double[] out = new double[frames];
            for (int n = 0; n < frames; n++) {
                out[n] = noise * rnd.nextGaussian();
            }
            for (int i = 0; i < 5; i++) {
                boolean on = i == PhaseAnalysis.SUB ? switchAt >= 0 : fade == PhaseAnalysis.CENTRE
                        || fade == PhaseAnalysis.TILT || fade == i / 2;
                double g = fade == PhaseAnalysis.TILT && i < 2
                        ? Math.pow(10, -PhaseAnalysis.TILT_STEPS * 1.25 / 20) : 1;
                for (int n = i == PhaseAnalysis.SUB ? switchAt : 0; on && n < frames; n++) {
                    for (int echo = 0; echo < 2; echo++) {
                        int at = n - latency - delay[i] - echo * 144;
                        if (at >= 0 && 2 * at < stereo.length) {
                            double l = stereo[2 * at] / 32768.0, r = stereo[2 * at + 1] / 32768.0;
                            double x = i == PhaseAnalysis.SUB ? (l + r) / 2 : i % 2 == 0 ? l : r;
                            out[n] += g * pol[i] * gain[i] * (echo == 0 ? 1 : 0.4) * x;
                        }
                    }
                }
            }
            return out;
        }
    }

    private static PhaseAnalysis.Result run(Car car, boolean subOn) {
        try {
            return PhaseAnalysis.run(car, subOn);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String verdicts(PhaseAnalysis.Result r) {
        String s = "";
        for (int v : r.verdict) {
            s += "IO.?xHAW".charAt(v);
        }
        return s;
    }

    private static void expect(String what, String wired, boolean subOn, int kind, String verdicts,
            String says, int takes) {
        Car car = new Car().speakers(wired);
        PhaseAnalysis.Result r = run(car, subOn);
        boolean ok = r.kind == kind && verdicts(r).equals(verdicts)
                && (says == null || r.text.contains(says)) && (takes == 0 || car.takes == takes);
        check(what + ": " + verdicts(r) + ", " + car.takes + " takes, \"" + r.text + "\"", ok);
    }

    static int run() {
        int ok = PhaseAnalysis.OK, filter = PhaseAnalysis.FILTER, wiring = PhaseAnalysis.WIRING;
        expect("four speakers in phase", "++++.", false, ok, "IIIIx", "as it is.", 2);
        expect("front only, in phase", "++...", false, ok, "II..x", "as it is.", 2);
        expect("front only, one inverted", "+-...", false, filter, "OO..x", "correction on", 2);
        expect("rear only, one inverted", "..-+.", false, filter, "..OOx", "correction on", 2);
        expect("left against right at both ends", "-+-+.", false, filter, "OOOOx",
                "correction on", 2);
        expect("diagonal", "+--+.", false, filter, "OOOOx", "correction on", 2);
        Car odd = new Car().speakers("+++-.");
        PhaseAnalysis.Result oddR = run(odd, false);
        check("one speaker odd, rear 1.9 m further: one rear marked, " + verdicts(oddR) + ", "
                + odd.takes + " takes", oddR.kind == wiring && odd.takes == 5
                && verdicts(oddR).matches("II(WO|OW)x") && oddR.text.contains("marked red"));
        for (String wired : new String[] {"+++-.", "++-+.", "+-++.", "-+++."}) {
            Car near = new Car().speakers(wired);
            near.delay[2] = near.delay[0] + 20;
            near.delay[3] = near.delay[1] + 20;
            PhaseAnalysis.Result nr = run(near, false);
            int w = wired.indexOf('-');
            char[] want = "IIIIx".toCharArray();
            want[w] = 'W';
            want[w ^ 1] = 'O';
            check("one speaker odd, rear 0.14 m further: " + verdicts(nr) + " (" + new String(want)
                    + ")", nr.kind == wiring && verdicts(nr).equals(new String(want)));
        }
        expect("three speakers", ".+--.", false, ok, ".AIIx", null, 3);
        expect("one speaker", "+....", false, ok, "A...x", "left and right pair", 3);
        expect("subwoofer, speakers in phase", "+++++", true, ok, "IIIIx", null, 2);
        expect("subwoofer output on, none connected", "+-...", true, filter, "OO...", null, 3);
        expect("left against right with a subwoofer", "+-+-+", true, wiring, "OWOWH",
                "speakers marked red", 4);

        Car quiet = new Car().speakers("++...");
        quiet.gain[1] = 0.1;
        PhaseAnalysis.Result r = run(quiet, false);
        check("a pair with one speaker 20 dB down is unclear: " + verdicts(r),
                r.kind == PhaseAnalysis.STOPPED && verdicts(r).startsWith("??"));
        Car silent = new Car().speakers(".....");
        check("no speaker heard stops the run", run(silent, false).kind == PhaseAnalysis.STOPPED);
        for (int latency : new int[] {-14400, -26000, 0, 12000, 27000}) {
            Car late = new Car().speakers("+-+-.");
            late.latency = latency;
            late.noise = 0.01;
            check("playback delay of " + latency / 48 + " ms, more noise",
                    run(late, false).kind == filter);
        }
        return failed;
    }

    public static void main(String[] args) {
        System.exit(run() == 0 ? 0 : 1);
    }
}
