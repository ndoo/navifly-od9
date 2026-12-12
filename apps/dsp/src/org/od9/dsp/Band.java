package org.od9.dsp;

import org.json.JSONException;
import org.json.JSONObject;

final class Band {
    static final int NONE = 0, CHIP_BASS = 1, CHIP_TREBLE = 2;
    static final String[] TYPE_NAMES = {"Peak", "Low shelf", "High shelf"};

    int type;
    double f, gain, q;
    int chip;
    boolean auto;

    Band(int type, double f, double gain, double q, int chip) {
        this.type = type;
        this.f = f;
        this.gain = gain;
        this.q = q;
        this.chip = chip;
    }

    Band copy() {
        Band b = new Band(type, f, gain, q, chip);
        b.auto = auto;
        return b;
    }

    Biquad biquad(double fs) {
        return new Biquad(type, f, gain, q, fs);
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("t", type).put("f", f).put("g", gain).put("q", q).put("c", chip)
                .put("a", auto);
    }

    static Band fromJson(JSONObject o) throws JSONException {
        Band b = new Band(o.getInt("t"), o.getDouble("f"), o.getDouble("g"), o.getDouble("q"),
                o.optInt("c", NONE));
        b.auto = o.optBoolean("a");
        return b;
    }
}
