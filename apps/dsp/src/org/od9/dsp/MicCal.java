package org.od9.dsp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Microphone response: a calibration file in the format REW reads, or a roll-off model. */
final class MicCal {
    private static final Pattern SENS = Pattern.compile(
            "(?i)sens(?:itivity|\\s*factor)\\s*[=:]?\\s*(-?[0-9]+(?:[.,][0-9]+)?)\\s*dB(FS)?");

    final String name;
    /** Level from a "Sens Factor" or "Sensitivity" header, NaN when the file has none. */
    final double sensitivity;
    final boolean modelled;
    private final double[] f, db;
    private final double lo, hi;

    private MicCal(String name, double[] f, double[] db, double sensitivity) {
        this.name = name;
        this.f = f;
        this.db = db;
        this.sensitivity = sensitivity;
        modelled = false;
        lo = hi = 0;
    }

    private MicCal(String name, double lo, double hi) {
        this.name = name;
        this.lo = lo;
        this.hi = hi;
        f = db = null;
        sensitivity = Double.NaN;
        modelled = true;
    }

    /** Second-order roll-off at each end of a stated range. */
    static MicCal modelled(String name, double lo, double hi) {
        return new MicCal(name, lo, hi);
    }

    private static double number(String s) {
        return Double.parseDouble(s.indexOf('.') < 0 ? s.replace(',', '.') : s);
    }

    static MicCal read(String name, Reader in) throws IOException {
        List<double[]> pts = new ArrayList<>();
        double sens = Double.NaN;
        try (BufferedReader r = new BufferedReader(in)) {
            String line;
            while ((line = r.readLine()) != null) {
                // a comma is a decimal mark only in a file that has no decimal points
                String[] t = line.trim().split(line.indexOf('.') < 0 ? "[\\s;]+|,\\s+" : "[\\s,;]+");
                try {
                    double fr = number(t[0]), d = number(t[1]);
                    if (fr > 0 && (pts.isEmpty() || fr > pts.get(pts.size() - 1)[0])) {
                        pts.add(new double[] {fr, d});
                    }
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    Matcher m = SENS.matcher(line);
                    if (pts.isEmpty() && m.find()) {
                        sens = number(m.group(1));
                    }
                }
            }
        }
        if (pts.size() < 2) {
            throw new IOException("fewer than two data points");
        }
        double[] f = new double[pts.size()], db = new double[pts.size()];
        for (int i = 0; i < f.length; i++) {
            f[i] = pts.get(i)[0];
            db[i] = pts.get(i)[1];
        }
        return new MicCal(name, f, db, sens);
    }

    /** Mic response in dB at a frequency; a file's ends are held flat. */
    double at(double freq) {
        if (modelled) {
            return -10 * Math.log10(1 + Math.pow(lo / freq, 4))
                    - 10 * Math.log10(1 + Math.pow(freq / hi, 4));
        }
        if (freq <= f[0]) {
            return db[0];
        }
        for (int i = 1; i < f.length; i++) {
            if (freq <= f[i]) {
                double t = Math.log(freq / f[i - 1]) / Math.log(f[i] / f[i - 1]);
                return db[i - 1] + t * (db[i] - db[i - 1]);
            }
        }
        return db[db.length - 1];
    }

    String describe() {
        if (modelled) {
            return String.format(Locale.US, "modelled roll-off, %.0f Hz–%.0f kHz", lo, hi / 1000);
        }
        return String.format(Locale.US, "%d points, %.0f Hz–%.0f kHz", f.length, f[0],
                f[f.length - 1] / 1000);
    }
}
