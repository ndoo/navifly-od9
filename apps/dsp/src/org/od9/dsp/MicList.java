package org.od9.dsp;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** The microphones of assets/mics.json. */
final class MicList {
    /** unit: a calibration file per microphone; data: a curve in assets; model: stated range only. */
    static final String UNIT = "unit", DATA = "data", MODEL = "model";

    static final class Entry {
        String maker, name, conn, kind, file, note, source;
        double lo, hi;

        String title() {
            return maker + " " + name + (source == null ? "" : " (" + source + ")");
        }

        String detail() {
            return conn + " · " + (UNIT.equals(kind) ? "calibration file per microphone"
                    : !DATA.equals(kind) ? "modelled from the stated range"
                            : "Datasheet".equals(source) ? "response from the maker's chart"
                                    : "measured response built in");
        }

        /** What the user has to know before measuring with this microphone, or null. */
        String warning() {
            String direction = "Directional microphone: its distance to a speaker and its direction "
                    + "change the result. Point it at the roof from the head position.";
            if ("directional".equals(note)) {
                return direction;
            }
            if ("switches".equals(note)) {
                return direction + " Set the bass roll-off and presence switches to flat.";
            }
            if ("processing".equals(note)) {
                return direction + " Switch its built-in processing off, or use the XLR output.";
            }
            if ("omni".equals(note)) {
                return "No response data for this microphone: it is taken as flat over its stated "
                        + "range.";
            }
            return null;
        }

        /** The response to remove from a measurement, without a per-microphone file. */
        MicCal response(Context c) throws IOException {
            if (DATA.equals(kind)) {
                try (InputStream in = c.getAssets().open(file)) {
                    return MicCal.read(title(), new InputStreamReader(in, "UTF-8"));
                }
            }
            return lo > 0 ? MicCal.modelled(title(), lo, hi) : null;
        }
    }

    private MicList() {
    }

    static List<Entry> load(Context c) {
        List<Entry> out = new ArrayList<>();
        try (InputStream in = c.getAssets().open("mics.json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0;) {
                b.write(buf, 0, n);
            }
            JSONArray a = new JSONArray(b.toString("UTF-8"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.maker = o.getString("maker");
                e.name = o.getString("name");
                e.conn = o.optString("conn", "");
                e.kind = o.optString("kind", MODEL);
                e.file = o.optString("file", null);
                e.note = o.optString("note", null);
                e.source = o.optString("source", null);
                e.lo = o.optDouble("lo", 0);
                e.hi = o.optDouble("hi", 0);
                out.add(e);
            }
        } catch (IOException | JSONException e) {
            // an unreadable list leaves the two fixed choices
        }
        return out;
    }
}
