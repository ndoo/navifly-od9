package org.od9.dsp;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Preset {
    String name;
    boolean builtin;
    String source;
    boolean hardware;
    int bass, treble;
    List<Band> bands = new ArrayList<>();

    static Preset flat() {
        Preset p = new Preset();
        p.name = "Flat";
        p.builtin = true;
        return p;
    }

    private static Preset builtin(String name, String source, Band... bands) {
        Preset p = new Preset();
        p.name = name;
        p.source = source;
        p.builtin = true;
        for (Band b : bands) {
            p.bands.add(b);
        }
        return p;
    }

    private static Band shelf(boolean low, double f, double gain, double q) {
        return new Band(low ? Biquad.LOW_SHELF : Biquad.HIGH_SHELF, f, gain, q, Band.NONE);
    }

    static Preset harman() {
        return builtin("Harman curve", "room, all listeners",
                shelf(true, 105, 6.0, 0.68),
                new Band(Biquad.PEAK, 8550, -2.5, 0.3, Band.NONE),
                shelf(false, 16700, -4.5, 0.77));
    }

    static Preset[] researched() {
        return new Preset[] {
            harman(),
            builtin("Harman trained", "room, trained listeners",
                    shelf(true, 135, 4.5, 0.5),
                    shelf(false, 5100, -7.5, 0.43),
                    new Band(Biquad.PEAK, 12900, 2.5, 0.88, Band.NONE)),
            builtin("Harman car", "in-car target",
                    shelf(true, 92, 8.5, 0.7),
                    shelf(false, 9450, -5.5, 0.38)),
            builtin("Room tilt", "B&K 1974",
                    shelf(true, 460, 2.0, 0.47),
                    shelf(false, 4650, -4.0, 0.39)),
            builtin("Low volume", "ISO 226",
                    shelf(true, 125, 5.5, 0.38),
                    shelf(false, 9850, 1.5, 1.02)),
        };
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("name", name).put("hw", hardware).put("bass", bass)
                .put("treble", treble).put("bands", bandsToJson(bands));
    }

    static Preset fromJson(JSONObject o) throws JSONException {
        Preset p = new Preset();
        p.name = o.optString("name", null);
        p.hardware = o.optBoolean("hw");
        p.bass = o.optInt("bass");
        p.treble = o.optInt("treble");
        p.bands = bandsFromJson(o.optJSONArray("bands"));
        return p;
    }

    static List<Band> bandsFromJson(JSONArray a) throws JSONException {
        List<Band> l = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            l.add(Band.fromJson(a.getJSONObject(i)));
        }
        return l;
    }

    static JSONArray bandsToJson(List<Band> bands) throws JSONException {
        JSONArray a = new JSONArray();
        for (Band b : bands) {
            a.put(b.toJson());
        }
        return a;
    }
}
