package org.od9.dsp;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/** Checks of the classes that need no Android runtime; run by test/run.sh. */
public final class HostTest {
    private static int failed;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (!ok) {
            failed++;
        }
    }

    private static void near(String what, double got, double want, double tol) {
        check(String.format("%s: %.3f (want %.3f ± %.2f)", what, got, want, tol),
                Math.abs(got - want) <= tol);
    }

    private static int at(double f) {
        int best = 0;
        for (int i = 1; i < Split.N; i++) {
            if (Math.abs(Math.log(Split.FREQ[i] / f)) < Math.abs(Math.log(Split.FREQ[best] / f))) {
                best = i;
            }
        }
        return best;
    }

    private static double rms(double[] a, double[] b, double lo, double hi) {
        double s = 0;
        int n = 0;
        for (int i = 0; i < Split.N; i++) {
            if (Split.FREQ[i] >= lo && Split.FREQ[i] <= hi) {
                s += (a[i] - b[i]) * (a[i] - b[i]);
                n++;
            }
        }
        return Math.sqrt(s / n);
    }

    private static void biquad() {
        double fs = 48000;
        near("peak +6 dB at centre", new Biquad(Biquad.PEAK, 1000, 6, 1.4, fs).db(1000, fs), 6, 0.01);
        near("peak far below", new Biquad(Biquad.PEAK, 1000, 6, 1.4, fs).db(30, fs), 0, 0.05);
        near("low shelf plateau", new Biquad(Biquad.LOW_SHELF, 200, -8, 0.7, fs).db(20, fs), -8, 0.1);
        near("low shelf far above", new Biquad(Biquad.LOW_SHELF, 200, -8, 0.7, fs).db(8000, fs), 0, 0.05);
        near("high shelf plateau", new Biquad(Biquad.HIGH_SHELF, 3000, 4, 0.7, fs).db(20000, fs), 4, 0.1);
        near("two-tap section at 0 Hz", Biquad.fir(1.6, -0.2).db(0.001, fs), 20 * Math.log10(1.4), 0.01);
    }

    private static void chip() {
        boolean ok = true;
        for (int p = -7; p <= 7; p++) {
            ok &= ChipModel.position(ChipModel.serviceValue(p)) == p;
        }
        check("service value round trip for the 15 tone positions", ok);
        check("stock volume index 10 is 27.5 dB", ChipModel.attenuationForVolume(10, 40) == 27.5);
        check("0-50 volume index 28 is 27.5 dB", ChipModel.attenuationForVolume(28, 50) == 27.5);
        check("0-50 volume index 1 is 61.25 dB", ChipModel.attenuationForVolume(1, 50) == 61.25);
        check("0-50 volume index 0 is 78.75 dB", ChipModel.attenuationForVolume(0, 50) == 78.75);
    }

    private static void split() {
        ChipModel m = new ChipModel();
        Split s = new Split(m, 48000);
        List<Band> bands = new ArrayList<>();
        bands.add(m.bassBand(4));
        s.choose(bands, 0, 0, false);
        check("chip-shaped target goes to the chip alone", s.bassPos == 2 && s.treblePos == 0
                && !s.eqActive && s.sections.isEmpty() && s.preGainDb == 0);
        bands.clear();
        bands.add(new Band(Biquad.PEAK, 1000, 3, 2, Band.NONE));
        s.choose(bands, 0, 0, false);
        check("narrow mid band is left to software", s.eqActive && s.sections.size() >= 1);
        near("software pre-gain covers the boost", s.preGainDb + s.peak, -0.2, 0.01);
        double[] sum = new double[Split.N];
        for (int i = 0; i < Split.N; i++) {
            sum[i] = s.chip[i] + s.residual[i];
        }
        near("chip plus remainder equals the target", rms(sum, s.target, 20, 20000), 0, 1e-9);
        int before = s.sections.size();
        List<Band> cal = new ArrayList<>();
        cal.add(new Band(Biquad.PEAK, 60, -6, 4, Band.NONE));
        s.setCalibration(cal);
        s.choose(bands, 0, 0, false);
        check("a correction adds a section and keeps the target and the chip choice",
                s.sections.size() == before + 1 && s.bassPos == 0 && s.userEq
                && rms(s.target, s.curve(bands), 20, 20000) < 1e-9);
        bands.clear();
        s.choose(bands, 0, 0, false);
        check("a correction alone keeps the software part running", s.active && !s.userEq
                && s.sections.size() == 1 && s.preGainDb == 0);
        s.capacity = 0;
        s.choose(bands, 0, 0, false);
        check("sections stay within the capacity of the library", s.sections.isEmpty());
    }

    private static void fit() {
        Split s = new Split(new ChipModel(), 48000);
        List<Band> want = new ArrayList<>();
        want.add(new Band(Biquad.PEAK, 62, -6, 3, Band.NONE));
        want.add(new Band(Biquad.PEAK, 2100, -3, 1, Band.NONE));
        want.add(new Band(Biquad.PEAK, 140, 2.5, 2, Band.NONE));
        double[] corr = s.curve(want), w = new double[Split.N];
        java.util.Arrays.fill(w, 1);
        long t0 = System.nanoTime();
        List<Band> got = BandFit.fit(s, corr, w, 12);
        double ms = (System.nanoTime() - t0) / 1e6;
        near("fit of a three-band curve, RMS error in dB", rms(s.curve(got), corr, 30, 16000), 0, 0.4);
        boolean broad = true;
        for (Band b : got) {
            broad &= b.chip == Band.NONE && b.q <= BandFit.maxQ(b.f);
            broad &= Math.abs(b.gain) >= 0.15;
        }
        check("fitted bands respect the Q limit by frequency (" + got.size() + " bands, "
                + Math.round(ms) + " ms)", broad && got.size() <= 12);
        check("flat correction gives no bands", BandFit.fit(s, new double[Split.N], w, 12).isEmpty());
        double[] cabin = new double[Split.N];
        for (int i = 0; i < Split.N; i++) {
            double o = Math.log(Split.FREQ[i] / 20) / Math.log(2);
            cabin[i] = Math.max(-12, Math.min(3, 4 * Math.sin(2.1 * o) + 3 * Math.sin(5.3 * o + 1)
                    - 2 * Math.sin(0.9 * o + 2)));
        }
        t0 = System.nanoTime();
        List<Band> few = BandFit.fit(s, cabin, w, 8), many = BandFit.fit(s, cabin, w, 40);
        ms = (System.nanoTime() - t0) / 1e6;
        double eFew = rms(s.curve(few), cabin, 30, 16000), eMany = rms(s.curve(many), cabin, 30, 16000);
        System.out.printf("        uneven curve: RMS error %.2f dB with %d bands, %.2f dB with %d (%d ms)%n",
                eFew, few.size(), eMany, many.size(), Math.round(ms));
        check("more bands follow an uneven curve more closely", eMany < 0.5 * eFew);
    }

    private static void mic() throws IOException {
        MicCal a = MicCal.read("a", new StringReader("\"Sens Factor =-1.23dB, SERNO: 0000000\"\n"
                + "10.054\t-5.5\n20.0 -1.0 0.0\n1000, 0.0\n20000, 2.0\n"));
        near("Sens Factor header", a.sensitivity, -1.23, 1e-9);
        near("value at a listed point", a.at(20), -1, 1e-9);
        near("log interpolation", a.at(Math.sqrt(1000 * 20000.0)), 1, 1e-9);
        near("held flat above the file", a.at(30000), 2, 1e-9);
        MicCal b = MicCal.read("b", new StringReader("* comment\nSensitivity 12,5 dBFS\n20 -3,5\n100 0,25\n"));
        near("Sensitivity header with decimal comma", b.sensitivity, 12.5, 1e-9);
        near("decimal comma data", b.at(100), 0.25, 1e-9);
        java.io.File[] curves = new java.io.File("assets/mics").listFiles();
        boolean parsed = curves != null && curves.length > 0;
        for (java.io.File f : parsed ? curves : new java.io.File[0]) {
            MicCal m = MicCal.read(f.getName(), new java.io.FileReader(f));
            parsed &= Math.abs(m.at(1000)) < 1.5 && m.at(60) < m.at(1000);
        }
        check("built-in curves parse and sit near 0 dB at 1 kHz", parsed);
        MicCal sm58 = MicCal.read("s", new java.io.FileReader("assets/mics/shure-sm58-surrey.txt"));
        check("Surrey SM58 has the bass roll-off and the presence peak",
                sm58.at(55) < -6 && sm58.at(5300) > 3 && sm58.at(5300) > sm58.at(2000));
        MicCal c = MicCal.modelled("c", 50, 15000);
        near("modelled roll-off at the low edge", c.at(50), -3.01, 0.02);
        near("modelled response mid-band", c.at(1000), 0, 0.01);
        near("modelled roll-off an octave below", c.at(25), -12.3, 0.1);
        boolean threw = false;
        try {
            MicCal.read("d", new StringReader("no numbers here\n"));
        } catch (IOException e) {
            threw = true;
        }
        check("a file without data is rejected", threw);
    }

    private static void measure() {
        double[] sig = Measure.signal();
        double fs = Measure.FS;
        Biquad q = new Biquad(Biquad.PEAK, 100, 6, 2, fs);
        double[] rec = new double[Measure.N];
        int delay = 2400;
        double z1 = 0, z2 = 0;
        for (int i = 0; i + delay < Measure.N; i++) {
            double x = sig[i], y = q.b0 * x + z1;
            z1 = q.b1 * x - q.a1 * y + z2;
            z2 = q.b2 * x - q.a2 * y;
            rec[i + delay] = y;
        }
        double[] r = Measure.response(rec);
        near("response of a +6 dB peak at 100 Hz", r[at(100)], 5.5, 0.6);
        near("response away from the peak", r[at(1000)], 0, 0.2);
        near("response in the top octave", r[at(12000)], 0, 0.3);
        near("smoothing in the bass", Measure.smoothingOctaves(60), 1 / 6.0, 1e-9);
        near("smoothing at 1 kHz", Measure.smoothingOctaves(1000), 1 / 3.0, 1e-9);
        near("smoothing at 8 kHz", Measure.smoothingOctaves(8000), 1, 1e-9);

        double[] meas = new double[Split.N], noise = new double[Split.N];
        java.util.Arrays.fill(noise, -40);
        for (int i = 0; i < Split.N; i++) {
            double f = Split.FREQ[i];
            meas[i] = (f > 55 && f < 70 ? 10 : 0)          // narrow peak
                    + (f > 180 && f < 200 ? -8 : 0)        // dip narrower than a third of an octave
                    + (f > 400 && f < 800 ? -10 : 0);      // wide dip
        }
        Measure.Cabin c = Measure.cabin(meas, noise, null);
        check("a clean sweep is accepted", c != null);
        double level = c.rel[at(1500)];
        double[] d = Measure.correction(c, new double[Split.N]);
        near("peak is cut in full, up to the limit", d[at(62)],
                Math.max(-(10 + level), -Measure.CUT_DB), 0.01);
        near("narrow dip gets no boost", d[at(190)], 0, 0.01);
        near("wide dip is boosted to the limit", d[at(560)], Measure.BOOST_DB, 0.01);
        java.util.Arrays.fill(noise, -15);
        check("a sweep 15 dB above the noise is refused", Measure.cabin(meas, noise, null) == null);
        java.util.Arrays.fill(noise, -40);
        MicCal rolled = MicCal.modelled("m", 200, 20000);
        Measure.Cabin m = Measure.cabin(meas, noise, rolled);
        check("frequencies beyond the microphone cap are not trusted", !m.ok[at(25)] && m.ok[at(300)]);
    }

    public static void main(String[] args) throws IOException {
        biquad();
        chip();
        split();
        fit();
        mic();
        measure();
        failed += PhaseTest.run();
        System.out.println(failed == 0 ? "all passed" : failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
